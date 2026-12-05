import base64
import binascii
import hashlib
import hmac
import io
import os
import time
from PIL import Image, ImageOps, UnidentifiedImageError
from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

app = FastAPI(title="光迹 AI 内部服务", version="0.4.0")


@app.get("/health")
def health():
    return {"service": "guangji-ai", "status": "ok"}


def require_internal_token(value: str):
    token = os.getenv("AI_INTERNAL_TOKEN", "")
    if not token:
        raise HTTPException(503, "内部服务令牌未配置")
    if not hmac.compare_digest(value, token):
        raise HTTPException(401, "内部服务认证失败")


class ImageInput(BaseModel):
    image_base64: str = Field(min_length=1, max_length=14_000_000)


@app.post("/internal/images/preprocess")
def preprocess_image(data: ImageInput, x_internal_token: str = Header(default="")):
    require_internal_token(x_internal_token)
    try:
        raw = base64.b64decode(data.image_base64, validate=True)
        if len(raw) > 10 * 1024 * 1024:
            raise HTTPException(413, "图片超过 10 MB")
        with Image.open(io.BytesIO(raw)) as source:
            # iPhone 的 HDR/深度照片常以 .jpg 保存，Pillow 会识别为 MPO（多图 JPEG），仍属 JPEG 兼容格式
            if source.format not in {"JPEG", "MPO", "PNG"}:
                raise HTTPException(415, "仅支持 JPEG 或 PNG 图片")
            if source.width * source.height > 40_000_000:
                raise HTTPException(413, "图片分辨率过大")
            image = ImageOps.exif_transpose(source).convert("RGB")
            width, height = image.size
            image.thumbnail((2048, 2048))
            output = io.BytesIO()
            image.save(output, format="JPEG", quality=88, optimize=True)
            return {"width": width, "height": height, "processed_width": image.width,
                    "processed_height": image.height, "mime_type": "image/jpeg",
                    "image_base64": base64.b64encode(output.getvalue()).decode("ascii"),
                    "capture_metadata_available": False}
    except (binascii.Error, ValueError, UnidentifiedImageError, OSError, Image.DecompressionBombError):
        raise HTTPException(400, "图片内容无效")


class VectorSearchInput(BaseModel):
    vector: list[float] = Field(default_factory=list, max_length=8192)
    query: str = Field(default="", max_length=1000)
    limit: int = Field(default=5, ge=1, le=20)
    index_version: int = Field(default=0, ge=0, le=1_000_000)
    trace_id: str = Field(default="", max_length=64)


def _chunk_key(item: dict) -> str:
    document_id = item.get("document_id")
    if document_id is not None:
        content = str(item.get("content") or "")
        return f"{document_id}:{hashlib.sha1(content.encode('utf-8')).hexdigest()[:16]}"
    return str(item.get("id") or f"{item.get('document_id')}:{item.get('content')}")


def rrf(*rankings: list[dict], limit: int, k: int = 60) -> list[dict]:
    """Fuse ranked lists. The resulting rank score is explicitly not confidence."""
    fused: dict[str, dict] = {}
    for source, ranking in zip(("vector", "es"), rankings):
        for rank, item in enumerate(ranking, 1):
            key = _chunk_key(item)
            entry = fused.get(key)
            if entry is None:
                entry = dict(item)
                entry["rrfScore"] = 0.0
                entry["vectorRank"] = None
                entry["esRank"] = None
                entry["vectorScore"] = None
                entry["esScore"] = None
                fused[key] = entry
            entry["rrfScore"] += 1 / (k + rank)
            entry[f"{source}Rank"] = rank
            entry[f"{source}Score"] = item.get("score")
    return sorted(fused.values(), key=lambda item: item["rrfScore"], reverse=True)[:limit]


def _error_name(error: Exception) -> str:
    return error.__class__.__name__


@app.post("/internal/knowledge/search")
def knowledge_search(data: VectorSearchInput, x_internal_token: str = Header(default="")):
    require_internal_token(x_internal_token)
    from app import milvus_search
    try:
        if not data.query.strip() and not data.vector:
            raise HTTPException(400, "请提供 query 或 vector")
        # Recall more candidates before reranking. This materially improves the relevance
        # of the small context window passed to the plan-generation model.
        recall_limit = min(max(data.limit * 4, 10), 20)
        vector_items, keyword_items, errors = [], [], []
        version = int(data.index_version or 0)
        vector_status, es_status = "SKIPPED", "SKIPPED"
        vector_latency = es_latency = 0
        vector_error = es_error = None
        started = time.monotonic()
        try:
            if data.query.strip():
                from app import knowledge_index
                vector = knowledge_index.embed([data.query.strip()])[0]
            else:
                vector = data.vector
            vector_items = milvus_search.search(vector, recall_limit, index_version=version)
            vector_status = "OK"
        except Exception as error:
            vector_status = "FAILED"
            vector_error = _error_name(error)
            errors.append("VECTOR_UNAVAILABLE")
        vector_latency = int((time.monotonic() - started) * 1000)
        started = time.monotonic()
        try:
            from app import es_search
            keyword_items = es_search.search(data.query.strip(), recall_limit, index_version=version) if data.query.strip() else []
            es_status = "OK" if data.query.strip() else "SKIPPED"
        except Exception as error:
            es_status = "FAILED"
            es_error = _error_name(error)
            errors.append("BM25_UNAVAILABLE")
        es_latency = int((time.monotonic() - started) * 1000)
        if vector_status == "FAILED" and (es_status == "FAILED" or not data.query.strip()):
            raise HTTPException(503, "知识检索暂不可用：向量与关键词检索均失败")
        items = rrf(vector_items, keyword_items, limit=recall_limit)
        rerank_status, rerank_error = "SKIPPED", None
        insufficient = not items
        insufficient_reason = "NO_RESULTS" if not items else None
        # Rerank only after fusion; a reranker outage still returns the fused list and
        # is reported as unrated rather than pretending the fusion score is confidence.
        if data.query.strip() and items:
            from app import knowledge_index
            items, rerank_status, rerank_error = knowledge_index.rerank_with_status(
                data.query.strip(), items, data.limit * 2)
            if rerank_status == "FAILED":
                errors.append("RERANK_UNAVAILABLE")
            if rerank_status == "OK":
                threshold = float(os.getenv("RERANK_MIN_SCORE", "0.1"))
                rated = [item for item in items if float(item.get("rerank_score", 0)) >= threshold]
                if not rated:
                    insufficient = True
                    insufficient_reason = "LOW_RELEVANCE"
                items = rated
        items = items[:data.limit]
        return {
            "items": items,
            "degraded": errors,
            "fusion": "RRF",
            "fusionIsConfidence": False,
            "insufficient": insufficient,
            "insufficientReason": insufficient_reason,
            "relevanceRated": rerank_status == "OK",
            "trace": {
                "traceId": data.trace_id,
                "indexVersion": version,
                "vectorStatus": vector_status,
                "esStatus": es_status,
                "vectorLatencyMs": vector_latency,
                "esLatencyMs": es_latency,
                "vectorError": vector_error,
                "esError": es_error,
                "rerankStatus": rerank_status,
                "rerankError": rerank_error,
                "candidateCount": len(items),
                "degraded": errors,
            },
        }
    except HTTPException:
        raise
    except ValueError as error:
        raise HTTPException(503, f"知识检索不可用：{error}")
    except Exception:
        raise HTTPException(503, "知识检索服务不可用")


class KnowledgeDocument(BaseModel):
    id: int = Field(gt=0)
    version: int = Field(default=1, ge=1)
    title: str = Field(min_length=1, max_length=200)
    category: str = Field(default="", max_length=80)
    content: str = Field(min_length=1, max_length=200000)
    source: str = Field(default="", max_length=200)
    content_hash: str = Field(default="", max_length=64)
    index_version: int = Field(default=0, ge=0, le=1_000_000)
    targets: list[str] = Field(default_factory=lambda: ["vector", "es"], max_length=2)


@app.post("/internal/knowledge/index")
def knowledge_index(data: KnowledgeDocument, x_internal_token: str = Header(default="")):
    require_internal_token(x_internal_token)
    from app import knowledge_index as indexer
    try:
        result = indexer.index_document(data.model_dump(), targets=data.targets, index_version=data.index_version)
        return result
    except ValueError as error:
        raise HTTPException(503, f"知识索引不可用：{error}")
    except Exception:
        raise HTTPException(503, "知识索引服务不可用")


class KnowledgeRef(BaseModel):
    id: int = Field(gt=0)
    index_version: int = Field(default=0, ge=0, le=1_000_000)
    targets: list[str] = Field(default_factory=lambda: ["vector", "es"], max_length=2)


@app.post("/internal/knowledge/delete")
def knowledge_delete(data: KnowledgeRef, x_internal_token: str = Header(default="")):
    require_internal_token(x_internal_token)
    from app import knowledge_index as indexer
    try:
        return indexer.delete_document(data.id, targets=data.targets, index_version=data.index_version)
    except ValueError as error:
        raise HTTPException(503, f"知识索引不可用：{error}")
    except Exception:
        raise HTTPException(503, "知识索引服务不可用")


class GenerationRef(BaseModel):
    index_version: int = Field(gt=0, le=1_000_000)


@app.post("/internal/knowledge/generation/delete")
def knowledge_generation_delete(data: GenerationRef, x_internal_token: str = Header(default="")):
    require_internal_token(x_internal_token)
    from app import knowledge_index as indexer
    try:
        return indexer.drop_generation(data.index_version)
    except ValueError as error:
        raise HTTPException(503, f"索引版本不可删除：{error}")
    except Exception:
        raise HTTPException(503, "索引版本删除服务不可用")
