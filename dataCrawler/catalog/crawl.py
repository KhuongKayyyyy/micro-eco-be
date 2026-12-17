"""Crawl one category from cellphones.com.vn into result/<category>.json (no DB access).

Usage (from micro-eco-be/dataCrawler/catalog):
    python crawl.py --category laptop                 # all sources of the category
    python crawl.py --category laptop --limit 3       # quick test: max 3 products per source
    python crawl.py --category sound --headless
    python crawl.py --category all

Resumable: products already in result/<category>.json with details are skipped on the next run.
Then load into Mongo with:  python import_mongo.py --category laptop
"""
import argparse
import json
import re
import time

from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.common.keys import Keys
from urllib.parse import urljoin

from common import RESULT_DIR, parse_price
from config import CATEGORIES, KNOWN_BRANDS, BRAND_ALIASES

LISTING_WAIT = 4
DETAIL_WAIT = 4
SHOW_MORE_WAIT = 2
MAX_SCROLL_ROUNDS = 40
SAVE_EVERY = 10
DETAIL_RETRIES = 3
RETRY_BACKOFF = 5
IGNORED_VIDEO = {"https://www.youtube.com/@CellphoneSOfficial"}
BANNER_HINT = "/banner_items/"
BASE = "https://cellphones.com.vn"


def restart_driver(driver, headless):
    try:
        driver.quit()
    except Exception:
        pass
    return make_driver(headless)


def make_driver(headless):
    opts = webdriver.ChromeOptions()
    if headless:
        opts.add_argument("--headless=new")
    opts.add_argument("--window-size=1400,1000")
    opts.add_argument("--lang=vi-VN")
    try:
        driver = webdriver.Chrome(options=opts)          # Selenium Manager (selenium >= 4.6)
    except Exception as first:
        print(f"[driver] Selenium Manager failed ({first}); trying webdriver_manager")
        from selenium.webdriver.chrome.service import Service
        from webdriver_manager.chrome import ChromeDriverManager
        driver = webdriver.Chrome(service=Service(ChromeDriverManager().install()), options=opts)
    driver.set_page_load_timeout(60)
    return driver


def text_of(el, css):
    found = el.find_elements(By.CSS_SELECTOR, css)
    return found[0].text.strip() if found and found[0].text else ""


def attr_of(el, css, attr):
    found = el.find_elements(By.CSS_SELECTOR, css)
    return (found[0].get_attribute(attr) or "").strip() if found else ""


def detect_brand(name):
    for brand in sorted(KNOWN_BRANDS + list(BRAND_ALIASES), key=len, reverse=True):
        if re.search(rf"(?<![\w-]){re.escape(brand)}(?![\w-])", name, re.IGNORECASE):
            return BRAND_ALIASES.get(brand, brand)
    return "Other"


# ------------------------------------------------------------------ listing
# Site layout as of 2026-12 (Next.js + Tailwind): cards = div.product-item
CARD = "div.product-item"


def find_show_more(driver):
    """'Show more' button of the product grid: any tag (it is a span/div, not a button) inside
    .category-product-list, outside product cards and outside the SEO text expander."""
    return driver.execute_script(r"""
      const L = document.querySelector('.category-product-list'); if (!L) return null;
      const c = [...L.querySelectorAll('*')].filter(e =>
          (e.textContent || '').trim() === 'Xem thêm' &&
          ![...e.children].some(ch => (ch.textContent || '').trim() === 'Xem thêm') &&
          !e.closest('div.product-item') && !e.closest('.show-more-btn'));
      if (!c.length) return null;
      const el = c[c.length - 1];
      return el.closest('button,a,[role=button],[data-slot=button]') || el;
    """)


def grid_cards(driver):
    """Only cards of the category grid (not 'hot sale' / suggestion carousels)."""
    return driver.find_elements(By.CSS_SELECTOR, ".category-product-list " + CARD) or \
        driver.find_elements(By.CSS_SELECTOR, CARD)


def crawl_listing(driver, source, limit):
    driver.get(source["url"])
    time.sleep(LISTING_WAIT)
    title = driver.title or ""
    if "404" in title or "không tìm thấy" in title.lower():
        raise RuntimeError(f"page not found ({title})")

    caps = [x for x in (limit, source.get("limit")) if x]
    max_items = min(caps) if caps else None
    stale = 0
    for _ in range(MAX_SCROLL_ROUNDS):
        count = len(grid_cards(driver))
        if max_items and count >= max_items:
            break
        # products are lazy-loaded: scroll to the last card first, then click "show more" if present
        cards = grid_cards(driver)
        if cards:
            driver.execute_script("arguments[0].scrollIntoView({block:'end'});", cards[-1])
        driver.execute_script("window.scrollBy(0, 600);")
        time.sleep(SHOW_MORE_WAIT)
        btn = find_show_more(driver)
        if btn:
            try:
                driver.execute_script("arguments[0].scrollIntoView({block:'center'}); arguments[0].click();", btn)
                time.sleep(SHOW_MORE_WAIT)
            except Exception:
                pass
        if len(grid_cards(driver)) <= count:
            stale += 1
            if stale >= 3:
                break
        else:
            stale = 0

    # read all cards in one JS call with textContent (Selenium .text is empty for off-screen cards)
    raw = driver.execute_script(JS_CARDS, CARD)
    items, seen = [], set()
    for c in raw:
        if max_items and len(items) >= max_items:
            break
        name = (c.get("name") or "").strip()
        link = urljoin(BASE, c.get("href") or "").split("?")[0]
        image = c.get("image") or ""
        if not name or not link.endswith(".html") or link in seen or BANNER_HINT in image:
            continue
        seen.add(link)
        items.append({
            "name": name,
            "link": link,
            "image": image,
            "price": parse_price(c.get("price")),
            "listPrice": parse_price(c.get("listPrice")),
            "description": (c.get("desc") or "").strip(),
            "brand": source.get("brand") or detect_brand(name),
            "subCategories": [source["sub"]] if source.get("sub") else [],
        })
    return items


JS_CARDS = r"""
const q = (el, s) => el.querySelector(s);
const txt = (el, s) => { const e = q(el, s); return e ? (e.textContent || '').trim() : ''; };
const L = document.querySelector('.category-product-list');
return [...(L || document).querySelectorAll(arguments[0])].map(card => {
  const a = q(card, 'a[href]'); const img = q(card, 'img'); const h = q(card, 'h3');
  return {name: h ? (h.getAttribute('title') || h.textContent || '') : '', href: a ? a.getAttribute('href') : '',
          image: img ? (img.getAttribute('src') || '') : '', price: txt(card, 'p.text-primary-600'),
          listPrice: txt(card, 'p.line-through'), desc: txt(card, '.coupon-price')};
});
"""


# ------------------------------------------------------------------ detail
JS_VARIANTS = r"""
const out = {configs: [], colors: []};
const heads = [...document.querySelectorAll('div')].filter(e => e.children.length === 0);
const seenCfg = new Set(), seenColor = new Set();
for (const h of heads) {
  const t = (h.innerText || '').trim();
  if (t !== 'Phiên bản' && t !== 'Màu sắc') continue;
  let box = h.parentElement; let ul = null;
  for (let i = 0; i < 3 && box && !ul; i++) { ul = box.querySelector('ul'); box = box.parentElement; }
  if (!ul) continue;
  if (t === 'Phiên bản') {
    for (const a of ul.querySelectorAll('li a[href]')) {
      const href = a.getAttribute('href'); const name = (a.innerText || '').trim().replace(/\n+/g, ' ');
      if (!name || seenCfg.has(href)) continue; seenCfg.add(href);
      out.configs.push({name, href, selected: a.className.includes('border-primary-500')});
    }
  } else {
    for (const li of ul.querySelectorAll('li')) {
      const box2 = li.querySelector('.flex-1') || li;
      const priceEl = box2.querySelector('.text-neutral-500');
      const price = priceEl ? priceEl.innerText.trim() : '';
      let name = (box2.innerText || '').replace(price, '').trim().replace(/\n+/g, ' ');
      if (!name || seenColor.has(name)) continue; seenColor.add(name);
      const img = li.querySelector('img');
      out.colors.push({name, price, image: img ? img.getAttribute('src') : ''});
    }
  }
}
return out;
"""

JS_SPECS = r"""
const dlg = [...document.querySelectorAll('[role=dialog]')].pop();
if (!dlg) return [];
const tabs = [...dlg.querySelectorAll('button')].map(b => (b.childNodes[0] && b.childNodes[0].textContent || '').trim()).filter(Boolean);
const active = [...dlg.querySelectorAll('button')].find(b => b.className.includes('text-primary-500'));
const rows = [];
for (const tr of dlg.querySelectorAll('tr')) {
  const tds = tr.querySelectorAll('td'); if (tds.length < 2) continue;
  let g = '', e = tr;
  while (e && e !== dlg && !g) {
    let p = e.previousElementSibling;
    while (p && !g) { const t = (p.innerText || '').trim().split('\n')[0]; if (tabs.includes(t)) g = t; p = p.previousElementSibling; }
    e = e.parentElement;
  }
  if (!g && active) g = (active.childNodes[0].textContent || '').trim();
  rows.push({group: g, name: tds[0].innerText.trim(), value: tds[1].innerText.trim()});
}
return rows;
"""


def read_json_ld(driver):
    for s in driver.find_elements(By.CSS_SELECTOR, "script[type='application/ld+json']"):
        try:
            data = json.loads(s.get_attribute("innerHTML") or "{}")
        except Exception:
            continue
        for it in (data if isinstance(data, list) else data.get("@graph", [data])):
            if isinstance(it, dict) and it.get("@type") == "Product":
                return it
    return {}


def crawl_detail(driver, url):
    driver.get(url)
    time.sleep(DETAIL_WAIT)
    ld = read_json_ld(driver)

    images = []
    for img in driver.find_elements(By.CSS_SELECTOR, ".swiper-product-gallery .swiper-slide img, .pdp-gallery-wrapper .swiper-slide img"):
        src = img.get_attribute("src") or ""
        if src and not src.startswith("data:") and BANNER_HINT not in src and src not in images:
            images.append(src)
    if not images and ld.get("image"):
        images = ld["image"] if isinstance(ld["image"], list) else [ld["image"]]

    # full specs from the specifications sheet; fallback = JSON-LD summary
    attributes = []
    try:
        btn = next(b for b in driver.find_elements(By.CSS_SELECTOR, "button, a") if (b.text or "").strip() == "Thông số")
        driver.execute_script("arguments[0].click();", btn)
        time.sleep(2)
        attributes = [r for r in driver.execute_script(JS_SPECS) if r.get("name")]
        driver.find_element(By.TAG_NAME, "body").send_keys(Keys.ESCAPE)
    except Exception:
        pass
    if not attributes:
        attributes = [{"group": "Thông số", "name": p.get("name", ""), "value": str(p.get("value", ""))}
                      for p in ld.get("additionalProperty") or [] if p.get("name")]

    offer = ld.get("offers") or {}
    offer = offer[0] if isinstance(offer, list) and offer else offer
    price = parse_price(offer.get("price")) if isinstance(offer, dict) else None

    v = driver.execute_script(JS_VARIANTS) or {}
    variants = []
    for c in v.get("configs", []):
        variants.append({"type": "CONFIG", "name": re.sub(r"\s+", " ", re.sub(r"(\d)(Sạc)", r"\1 \2", c["name"])).strip(),
                         "price": (price or None) if c.get("selected") else None, "image": "",
                         "link": urljoin(BASE + "/", c["href"]).split("?")[0]})
    for c in v.get("colors", []):
        variants.append({"type": "COLOR", "name": c["name"], "price": parse_price(c.get("price")),
                         "image": c.get("image") or "", "link": ""})

    video = ""
    for el in driver.find_elements(By.CSS_SELECTOR, "iframe[src*='youtube'], a[href*='youtube.com/watch'], a[href*='youtu.be'], img[src*='ytimg']"):
        raw = el.get_attribute("src") or el.get_attribute("href") or ""
        m = re.search(r"(?:/vi/|v=|youtu\.be/|/embed/)([\w-]{6,})", raw)
        if m:
            cand = f"https://www.youtube.com/watch?v={m.group(1)}"
            if cand not in IGNORED_VIDEO:
                video = cand
                break

    detail = {"images": images, "attributes": attributes, "variants": variants, "videoURL": video}
    if price:
        detail["price"] = price
    brand = (ld.get("brand") or {}).get("name") if isinstance(ld.get("brand"), dict) else None
    if brand:
        detail["ldBrand"] = brand
    return detail


# ------------------------------------------------------------------ main
def save(path, products, log):
    data = {"products": list(products.values()), "log": log}
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")


def crawl_category(key, args):
    cfg = CATEGORIES[key]
    RESULT_DIR.mkdir(parents=True, exist_ok=True)
    out = RESULT_DIR / f"{key}.json"
    products, log = {}, {"failed": []}
    if out.exists():
        old = json.loads(out.read_text(encoding="utf-8"))
        products = {p["link"]: p for p in old.get("products", [])}
        print(f"[{key}] resume: {len(products)} products already in {out.name}")

    driver = make_driver(args.headless)
    try:
        sources = [s for s in cfg["sources"]
                   if not getattr(args, "only", None) or any(o in s["url"] for o in args.only)]
        print(f"[{key}] listing pages: {len(sources)}/{len(cfg['sources'])}")
        for source in sources:
            try:
                items = crawl_listing(driver, source, args.limit)
                print(f"[{key}] {source['url']} -> {len(items)} products")
            except Exception as e:
                print(f"[{key}] FAIL listing {source['url']}: {e}")
                log["failed"].append({"stage": "listing", "url": source["url"], "reason": str(e)})
                continue
            for it in items:
                if it["link"] in products:
                    p = products[it["link"]]
                    p["subCategories"] = sorted(set(p.get("subCategories", [])) | set(it["subCategories"]))
                    if source.get("brand"):
                        p["brand"] = source["brand"]       # brand page wins over name detection
                else:
                    it["root"] = cfg["root"]
                    products[it["link"]] = it
            save(out, products, log)

        todo = [p for p in products.values() if "attributes" not in p]
        print(f"[{key}] detail pages to crawl: {len(todo)}")
        for i, p in enumerate(todo, 1):
            err = None
            for attempt in range(DETAIL_RETRIES):
                try:
                    p.update(crawl_detail(driver, p["link"]))
                    err = None
                    break
                except Exception as e:
                    err = e
                    if "timed out" in str(e).lower() or "invalid session" in str(e).lower():
                        driver = restart_driver(driver, args.headless)     # hung browser: start a fresh one
                    time.sleep(RETRY_BACKOFF * (attempt + 1))              # transient DNS/network errors
            if err is not None:
                log["failed"].append({"stage": "detail", "url": p["link"], "reason": str(err)[:300]})
            if i % SAVE_EVERY == 0:
                save(out, products, log)
                print(f"[{key}] detail {i}/{len(todo)}")
    finally:
        save(out, products, log)
        driver.quit()

    done = sum(1 for p in products.values() if "attributes" in p)
    print(f"[{key}] DONE {done}/{len(products)} with details, {len(log['failed'])} failures -> {out}")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--category", required=True, choices=list(CATEGORIES) + ["all"])
    ap.add_argument("--limit", type=int, help="max products per source (testing)")
    ap.add_argument("--headless", action="store_true")
    ap.add_argument("--only", nargs="+", metavar="TEXT",
                    help="only crawl listing pages whose URL contains one of these texts (details of unfinished products are still crawled)")
    args = ap.parse_args()
    for key in (CATEGORIES if args.category == "all" else [args.category]):
        crawl_category(key, args)


if __name__ == "__main__":
    main()
