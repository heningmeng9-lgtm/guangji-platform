"""Knowledge chunking, embedding and dual-index ingestion.

Java stays authoritative: this module only turns already-approved knowledge text into
vectors/BM25 documents and writes them to the two search backends.  The two writes are
deliberately not described as one atomic transaction: each side reports its own status
so a partial failure can be retried without rewriting the successful side.
"""
import hashlib
import json
import os
import urllib.request

DEFAULT_CHUNK = 600
DEFAULT_OVERLAP = 60
DEFAULT_RERANK_MODEL = "qwen3.7-text-rerank"
TARGETS = {"vector", "es"}


def _required(name: str) -> str:
    value = os.getenv(name, "").strip()
    if not value:
        raise ValueError(f"{name} 未配置")
    return value


def _base_collection() -> str:
    return _required("MILVUS_COLLECTION")


def collection_name(index_version: int) -> str:
    """A rebuild writes into a new collection; version 0 keeps the legacy base name."""
    base = _base_collection()
    return base if int(index_version) <= 0 else f"{base}_v{int(index_version)}"


def _milvus(index_version: int = 0):
    from pymilvus import MilvusClient

    uri = os.getenv("GUANGJI_MILVUS_URI", os.getenv("MILVUS_URI", "")).strip()
    if not uri:
        raise ValueError("GUANGJI_MILVUS_URI 未配置")
    token = os.getenv("MILVUS_TOKEN", "").strip()
    return MilvusClient(uri=uri, token=token or None), collection_name(index_version)


def _dimension() -> int:
    return int(os.getenv("MILVUS_VECTOR_DIMENSION", "1024"))


def content_hash(document: dict) -> str:
    value = (document or {}).get("content_hash") or ""
    if value:
        return str(value)
    return hashlib.sha256(str((document or {}).get("content", "")).encode("utf-8")).hexdigest()


def _error_text(error: Exception, limit: int = 300) -> str:
    message = f"{error.__class__.__name__}: {error}".strip()
    return message[:limit]


def chunk_text(text: str, size: int = DEFAULT_CHUNK, overlap: int = DEFAULT_OVERLAP) -> list[str]:
    text = (text or "").replace("\r\n", "\n").strip()
    if not text:
        return []
    chunks: list[str] = []
    buffer = ""
    for paragraph in [p.strip() for p in text.split("\n\n") if p.strip()]:
        pieces = [paragraph]
        if len(paragraph) > size:
            pieces = []
            step = max(1, size - overlap)
            for start in range(0, len(paragraph), step):
                piece = paragraph[start:start + size].strip()
                if piece:
                    pieces.append(piece)
                if start + size >= len(paragraph):
                    break
        for piece in pieces:
            if len(buffer) + len(piece) + 2 <= size:
                buffer = f"{buffer}\n\n{piece}" if buffer else piece
            else:
                if buffer:
                    chunks.append(buffer)
                buffer = piece
    if buffer:
        chunks.append(buffer)
    return chunks


def embed(texts: list[str]) -> list[list[float]]:
    key = _required("QWEN_API_KEY")
    base = os.getenv("QWEN_BASE_URL", "https://dashscope.aliyuncs.com/compatible-mode/v1").rstrip("/")
    model = os.getenv("QWEN_EMBEDDING_MODEL", "qwen3.7-text-embedding")
    vectors: list[list[float]] = []
    for start in range(0, len(texts), 10):
        batch = texts[start:start + 10]
        request = urllib.request.Request(
            f"{base}/embeddings",
            data=json.dumps({"model": model, "input": batch, "encoding_format": "float"}).encode("utf-8"),
            headers={"Authorization": f"Bearer {key}", "Content-Type": "application/json"},
            method="POST",
        )
        with urllib.request.urlopen(request, timeout=60) as response:
            payload = json.loads(response.read().decode("utf-8"))
        data = sorted(payload.get("data", []), key=lambda item: item.get("index", 0))
        if len(data) != len(batch):
            raise ValueError("嵌入服务返回数量不一致")
        vectors.extend([item["embedding"] for item in data])
    dim = _dimension()
    for vector in vectors:
        if len(vector) != dim:
            raise ValueError(f"向量维度 {len(vector)} 与 MILVUS_VECTOR_DIMENSION={dim} 不一致")
    return vectors


def rerank_with_status(query: str, candidates: list[dict], limit: int) -> tuple[list[dict], str, str | None]:
    """Return (items, status, error).  status is OK / SKIPPED / FAILED.

    A reranker outage must not be reported as a confidence score; callers receive FAILED
    and keep the fused order while marking the result as unrated.
    """
    if not candidates:
        return [], "SKIPPED", None
    model = os.getenv("QWEN_RERANK_MODEL", DEFAULT_RERANK_MODEL).strip()
    if not model:
        return candidates[:limit], "SKIPPED", None
    try:
        key = _required("QWEN_API_KEY")
        base = os.getenv("QWEN_BASE_URL", "https://dashscope.aliyuncs.com/compatible-mode/v1").rstrip("/")
        request = urllib.request.Request(
            f"{base}/reranks",
            data=json.dumps({
                "model": model,
                "query": query,
                "documents": [str(item.get("content", "")) for item in candidates],
                "top_n": min(limit, len(candidates)),
                "instruct": "Given a photography planning query, retrieve passages that provide accurate, practical and safe shooting guidance.",
            }).encode("utf-8"),
            headers={"Authorization": f"Bearer {key}", "Content-Type": "application/json"},
            method="POST",
        )
        with urllib.request.urlopen(request, timeout=30) as response:
            payload = json.loads(response.read().decode("utf-8"))
        results = payload.get("data") or payload.get("results") or payload.get("output", {}).get("results") or []
        if not results:
            return candidates[:limit], "FAILED", "rerank response empty"
        ordered = []
        for result in results:
            index = result.get("index") if isinstance(result, dict) else None
            if isinstance(index, int) and 0 <= index < len(candidates):
                item = dict(candidates[index])
                if isinstance(result, dict) and result.get("relevance_score") is not None:
                    item["rerank_score"] = float(result["relevance_score"])
                ordered.append(item)
        if not ordered:
            return candidates[:limit], "FAILED", "rerank response has no usable index"
        return ordered[:limit], "OK", None
    except Exception as error:
        # Search remains available if the optional second-pass provider is briefly unavailable.
        return candidates[:limit], "FAILED", _error_text(error)


def rerank(query: str, candidates: list[dict], limit: int) -> list[dict]:
    return rerank_with_status(query, candidates, limit)[0]


def _write_vector(document: dict, chunks: list[str], index_version: int) -> dict:
    vectors = embed(chunks)
    client, collection = _milvus(index_version)
    if not client.has_collection(collection):
        client.create_collection(
            collection_name=collection,
            dimension=_dimension(),
            primary_field_name="id",
            vector_field_name="vector",
            metric_type="COSINE",
            auto_id=True,
            enable_dynamic_field=True,
        )
    document_id = int(document["id"])
    client.delete(collection_name=collection, filter=f"document_id == {document_id}")
    rows = [
        {
            "vector": vector,
            "document_id": document_id,
            "version": int(document.get("version", 1)),
            "index_version": int(index_version),
            "content_hash": content_hash(document),
            "chunk_index": position,
            "title": document.get("title", ""),
            "category": document.get("category", ""),
            "source": document.get("source", ""),
            "content": chunk,
        }
        for position, (chunk, vector) in enumerate(zip(chunks, vectors))
    ]
    client.insert(collection_name=collection, data=rows)
    return {"status": "OK", "segments": len(rows), "error": None}


def _write_es(document: dict, chunks: list[str], index_version: int) -> dict:
    from app import es_search

    segments = es_search.replace_document(document, chunks, index_version)
    return {"status": "OK", "segments": int(segments), "error": None}


def index_document(document: dict, targets: list[str] | None = None, index_version: int = 0) -> dict:
    """Write the requested sides independently and return per-side outcomes."""
    selected = {str(item).lower() for item in (targets or ["vector", "es"])}
    unknown = selected - TARGETS
    if unknown:
        raise ValueError(f"未知索引目标：{','.join(sorted(unknown))}")
    chunks = chunk_text(document.get("content", ""))
    if not chunks:
        raise ValueError("知识内容为空，无法切分")
    version = int(index_version or 0)
    digest = content_hash(document)
    prepared = dict(document)
    prepared["content_hash"] = digest
    result = {
        "segments": len(chunks),
        "index_version": version,
        "content_hash": digest,
        "vector": {"status": "SKIPPED", "segments": 0, "error": None},
        "es": {"status": "SKIPPED", "segments": 0, "error": None},
    }
    if "vector" in selected:
        try:
            result["vector"] = _write_vector(prepared, chunks, version)
        except Exception as error:
            result["vector"] = {"status": "FAILED", "segments": 0, "error": _error_text(error)}
    if "es" in selected:
        try:
            result["es"] = _write_es(prepared, chunks, version)
        except Exception as error:
            result["es"] = {"status": "FAILED", "segments": 0, "error": _error_text(error)}
    return result


def delete_document(document_id: int, targets: list[str] | None = None, index_version: int = 0) -> dict:
    selected = {str(item).lower() for item in (targets or ["vector", "es"])}
    unknown = selected - TARGETS
    if unknown:
        raise ValueError(f"未知索引目标：{','.join(sorted(unknown))}")
    version = int(index_version or 0)
    result = {
        "index_version": version,
        "vector": {"status": "SKIPPED", "deleted": 0, "error": None},
        "es": {"status": "SKIPPED", "deleted": 0, "error": None},
    }
    if "vector" in selected:
        try:
            client, collection = _milvus(version)
            deleted = 0
            if client.has_collection(collection):
                mutation = client.delete(collection_name=collection, filter=f"document_id == {int(document_id)}")
                deleted = int(getattr(mutation, "delete_count", 0) or 0)
            result["vector"] = {"status": "OK", "deleted": deleted, "error": None}
        except Exception as error:
            result["vector"] = {"status": "FAILED", "deleted": 0, "error": _error_text(error)}
    if "es" in selected:
        try:
            from app import es_search

            result["es"] = {"status": "OK", "deleted": es_search.delete_document(document_id, version), "error": None}
        except Exception as error:
            result["es"] = {"status": "FAILED", "deleted": 0, "error": _error_text(error)}
    return result


def drop_generation(index_version: int) -> dict:
    """Remove a retired generation. Version 0 is the live legacy base and is refused."""
    version = int(index_version or 0)
    if version <= 0:
        raise ValueError("不能删除基础索引版本")
    result = {"index_version": version, "vector": None, "es": None}
    try:
        client, collection = _milvus(version)
        if client.has_collection(collection):
            client.drop_collection(collection_name=collection)
        result["vector"] = "OK"
    except Exception as error:
        result["vector"] = _error_text(error)
    try:
        from app import es_search

        es_search.drop_index(version)
        result["es"] = "OK"
    except Exception as error:
        result["es"] = _error_text(error)
    failures = [f"{side}: {result[side]}" for side in ("vector", "es") if result[side] != "OK"]
    if failures:
        # Keep the generation metadata so an admin can retry a partial delete.
        raise ValueError("；".join(failures))
    return result
