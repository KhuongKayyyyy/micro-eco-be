"""SKU model shared by the importer and the migration.

product  = one configuration of a model (e.g. "iPhone 17 Pro Max 256GB")
groupKey = shared by all configurations of the same model
skus[]   = one sellable unit per colour: {sku, color, price, listPrice, image}

SKU codes are derived from the product link (stable across Atlas / local DBs) or the product id.
"""
import re
from urllib.parse import urlparse

from common import slugify

CONFIG_IN_NAME = re.compile(r"(\d+\s*GB\s*[-/|]?\s*)?\d+\s*(GB|TB)\b", re.I)
NAME_NOISE = re.compile(r"\|.*$|\b(chính hãng|chinh hang|vn/a|việt nam|viet nam)\b", re.I)


def _path_slug(url):
    path = urlparse(url or "").path.strip("/")
    path = re.sub(r"\.html$", "", path)
    return slugify(path.split("/")[-1]) if path else ""


def group_key(name, link=None, variants=None):
    """Configs of one model list each other under 'Phiên bản' -> same set of links -> same key.
    Fallback for products without config links: the name without storage/RAM tokens."""
    links = [v.get("link") for v in (variants or []) if v.get("type") == "CONFIG" and v.get("link")]
    if links:
        if link:
            links.append(link)
        return "g-" + min(_path_slug(u) for u in links if _path_slug(u))
    base = NAME_NOISE.sub("", name or "")
    base = CONFIG_IN_NAME.sub("", base)
    return "n-" + slugify(base)


def config_name(name, link=None, variants=None):
    for v in variants or []:
        if v.get("type") == "CONFIG" and v.get("link") and link and _path_slug(v["link"]) == _path_slug(link):
            return v.get("name")
    found = list(CONFIG_IN_NAME.finditer(NAME_NOISE.sub("", name or "")))
    return re.sub(r"\s+", " ", found[-1].group(0)).strip() if found else None


def build_skus(base_code, price, list_price, images, variants):
    """COLOR variants -> SKUs. No colours -> one default SKU."""
    skus, used = [], set()
    for v in variants or []:
        if v.get("type") == "CONFIG":
            continue
        color = (v.get("name") or "").strip()
        if not color:
            continue
        code = f"{base_code}-{slugify(color)}"[:120]
        n = 2
        while code in used:
            code = f"{base_code}-{slugify(color)}-{n}"[:120]
            n += 1
        used.add(code)
        skus.append({"sku": code, "color": color,
                     "price": v.get("price") or price, "listPrice": v.get("listPrice") or list_price,
                     "image": v.get("image") or ""})
    if not skus:
        skus.append({"sku": f"{base_code}-default"[:120], "color": None, "price": price,
                     "listPrice": list_price, "image": (images or [""])[0] if images else ""})
    return skus


def base_code(link, product_id):
    return _path_slug(link) or str(product_id)
