"""Read-only vector search adapter; never updates business data."""
import math
import os
from functools import lru_cache
from pymilvus import MilvusClient


@lru_cache(maxsize=1)
def client() -> MilvusClient:
    # pymilvus also reads MILVUS_URI as its own global setting at import time.
    # Keep the application setting separate so a Milvus Lite file path remains valid.
    uri = os.getenv("GUANGJI_MILVUS_URI", os.getenv("MILVUS_URI", "http://127.0.0.1:19530"))
    token = os.getenv("MILVUS_TOKEN", "")
    return MilvusClient(uri=uri, token=token, timeout=5)


def collection_name(index_version: int = 0) -> str:
    base = os.getenv("MILVUS_COLLECTION", "").strip()
    if not base:
        raise RuntimeError("Milvus knowledge collection not configured")
    return base if int(index_version) <= 0 else f"{base}_v{int(index_version)}"


def search(vector: list[float], limit: int, index_version: int = 0) -> list[dict]:
    dimension = int(os.getenv("MILVUS_VECTOR_DIMENSION", "0"))
    if dimension <= 0:
        raise RuntimeError("Milvus knowledge collection not configured")
    if len(vector) != dimension or any(not math.isfinite(x) for x in vector):
        raise ValueError("Invalid vector")
    version = int(index_version or 0)
    milvus = client()
    # A fresh local Milvus Lite database has no collection until the first
    # knowledge entry is indexed. Treat that as an empty corpus, not an outage.
    if not milvus.has_collection(collection_name(version)):
        return []
    expression = f"index_version == {version}" if version > 0 else None
    result = milvus.search(collection_name=collection_name(version), data=[vector], limit=limit,
                             output_fields=["document_id", "version", "index_version", "content_hash",
                                            "chunk_index", "title", "content", "source"],
                             filter=expression, timeout=5)
    hits = result[0] if result else []
    return [{"id": str(hit["id"]), "score": float(hit["distance"]),
             "document_id": hit.get("entity", {}).get("document_id"),
             "version": hit.get("entity", {}).get("version"),
             "index_version": hit.get("entity", {}).get("index_version", version),
             "content_hash": hit.get("entity", {}).get("content_hash", ""),
             "chunk_index": hit.get("entity", {}).get("chunk_index", 0),
             "title": hit.get("entity", {}).get("title", ""),
             "content": hit.get("entity", {}).get("content", ""),
             "source": hit.get("entity", {}).get("source", "")} for hit in hits]
