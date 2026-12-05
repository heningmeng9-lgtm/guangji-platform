"""Small Elasticsearch adapter for the single-node BM25 side of hybrid RAG.

It uses the REST API directly to keep the FastAPI process small.  ES is optional
at runtime: callers receive a typed failure and can fall back to vector recall.
Rebuild generations use a suffixed index name; version 0 keeps the legacy base name.
"""
import json
import os
import urllib.error
import urllib.request


def _url() -> str:
    value = os.getenv("ES_URL", "").strip().rstrip("/")
    if not value:
        raise RuntimeError("ES_URL 未配置")
    return value


def _base_index() -> str:
    return os.getenv("ES_KNOWLEDGE_INDEX", "guangji-knowledge-v1").strip()


def index_name(index_version: int = 0) -> str:
    base = _base_index()
    return base if int(index_version) <= 0 else f"{base}-v{int(index_version)}"


def _index(index_version: int = 0) -> str:
    return index_name(index_version)


def _request(path: str, body: dict | None = None, method: str = "POST") -> dict:
    payload = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    request = urllib.request.Request(f"{_url()}{path}", data=payload,
                                     headers={"Content-Type": "application/json"}, method=method)
    try:
        with urllib.request.urlopen(request, timeout=5) as response:
            raw = response.read()
            return json.loads(raw.decode("utf-8")) if raw else {}
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", "replace")[:300]
        raise RuntimeError(f"ES 请求失败：{error.code} {detail}") from error
    except urllib.error.URLError as error:
        raise RuntimeError("ES 不可用") from error


def ensure_index(index_version: int = 0) -> None:
    name = _index(index_version)
    try:
        _request(f"/{name}", method="HEAD")
        return
    except RuntimeError as error:
        # A 404 from HEAD is expected on first ingestion; create a deliberately
        # tiny mapping with keyword fields for metadata filtering.
        if "404" not in str(error):
            raise
    _request(f"/{name}", {"settings": {"number_of_shards": 1, "number_of_replicas": 0,
             "refresh_interval": "30s"}, "mappings": {"properties": {
                 "document_id": {"type": "long"}, "version": {"type": "integer"},
                 "index_version": {"type": "integer"}, "content_hash": {"type": "keyword"},
                 "chunk_index": {"type": "integer"},
                 "title": {"type": "text"}, "category": {"type": "keyword"},
                 "content": {"type": "text"}, "source": {"type": "keyword"}}}}, "PUT")


def replace_document(document: dict, chunks: list[str], index_version: int = 0) -> int:
    ensure_index(index_version)
    versioned = _index(index_version)
    document_id = int(document["id"])
    _request(f"/{versioned}/_delete_by_query?refresh=true", {"query": {"term": {"document_id": document_id}}})
    lines: list[str] = []
    for position, chunk in enumerate(chunks):
        lines.extend([json.dumps({"index": {"_index": versioned, "_id": f"{document_id}:{document.get('version', 1)}:{position}"}}),
                      json.dumps({"document_id": document_id, "version": int(document.get("version", 1)),
                                  "index_version": int(index_version),
                                  "content_hash": document.get("content_hash", ""),
                                  "chunk_index": position,
                                  "title": document.get("title", ""), "category": document.get("category", ""),
                                  "source": document.get("source", ""), "content": chunk}, ensure_ascii=False)])
    request = urllib.request.Request(f"{_url()}/_bulk?refresh=true", data=("\n".join(lines) + "\n").encode("utf-8"),
        headers={"Content-Type": "application/x-ndjson"}, method="POST")
    with urllib.request.urlopen(request, timeout=15) as response:
        result = json.loads(response.read().decode("utf-8"))
    if result.get("errors"):
        raise RuntimeError("ES 批量写入部分失败")
    return len(chunks)


def delete_document(document_id: int, index_version: int = 0) -> int:
    ensure_index(index_version)
    result = _request(f"/{_index(index_version)}/_delete_by_query?refresh=true",
                      {"query": {"term": {"document_id": int(document_id)}}})
    return int(result.get("deleted", 0) or 0)


def drop_index(index_version: int) -> None:
    name = _index(index_version)
    try:
        _request(f"/{name}", method="DELETE")
    except RuntimeError as error:
        if "404" not in str(error):
            raise


def search(query: str, limit: int, index_version: int = 0) -> list[dict]:
    name = _index(index_version)
    body = {
        "size": limit,
        "query": {
            "bool": {
                "must": [{"multi_match": {"query": query, "fields": ["title^3", "content"],
                                          "operator": "or", "minimum_should_match": "30%"}}],
                **({"filter": [{"term": {"index_version": int(index_version)}}]} if int(index_version) > 0 else {}),
            }
        },
    }
    result = _request(f"/{name}/_search", body)
    return [{"id": str(hit.get("_id")), "score": float(hit.get("_score", 0)), **hit.get("_source", {})}
            for hit in result.get("hits", {}).get("hits", [])]
