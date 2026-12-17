"""Shared helpers for the catalog crawler / importer / migration."""
import os
import re
import unicodedata
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parents[2]          # micro-eco-be/
RESULT_DIR = Path(__file__).resolve().parent / "result"
PRODUCT_CLASS = "com.example.productService.entity.Product"
BRAND_CLASS = "com.example.productService.entity.Brand"
CATEGORY_CLASS = "com.example.productService.entity.ProductCategory"
DB_NAME = "micro-eco"


def resolve_mongo_uri(cli_uri=None):
    """--uri > env MONGO_URI > micro-eco-be/local-secrets.properties > localhost."""
    if cli_uri:
        return cli_uri
    if os.environ.get("MONGO_URI"):
        return os.environ["MONGO_URI"]
    secrets = ROOT_DIR / "local-secrets.properties"
    if secrets.exists():
        for line in secrets.read_text(encoding="utf-8").splitlines():
            if line.strip().startswith("MONGO_URI="):
                return line.split("=", 1)[1].strip()
    return "mongodb://localhost:27017"


def _add_public_dns_fallback():
    """mongodb+srv needs an SRV lookup; some routers' DNS time out on it. Try the system resolvers first,
    then public ones (Google, Cloudflare)."""
    try:
        import dns.resolver
        resolver = dns.resolver.Resolver(configure=True)
        for ns in ("8.8.8.8", "1.1.1.1"):
            if ns not in resolver.nameservers:
                resolver.nameservers.append(ns)
        resolver.lifetime = 30
        resolver.timeout = 5
        dns.resolver.default_resolver = resolver
    except Exception as e:
        print(f"[mongo] DNS fallback not configured: {e}")


def get_db(cli_uri=None):
    from pymongo import MongoClient
    uri = resolve_mongo_uri(cli_uri)
    if uri.startswith("mongodb+srv://"):
        _add_public_dns_fallback()
    host = "Atlas" if "mongodb.net" in uri else uri
    print(f"[mongo] connecting to {host} / {DB_NAME}")
    return MongoClient(uri, serverSelectionTimeoutMS=20000)[DB_NAME]


def parse_price(text):
    """Formatted VND price string -> int (e.g. 30.990.000 -> 30990000); text without digits -> None; numbers pass through."""
    if text is None:
        return None
    if isinstance(text, (int, float)):
        return int(text)
    digits = re.sub(r"[^\d]", "", str(text))
    return int(digits) if digits else None


def slugify(text):
    text = unicodedata.normalize("NFKD", str(text or "")).encode("ascii", "ignore").decode()
    text = re.sub(r"[^a-zA-Z0-9]+", "-", text).strip("-").lower()
    return text[:80] or "item"
