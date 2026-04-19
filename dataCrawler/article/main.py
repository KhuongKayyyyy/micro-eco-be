import json
import time
from datetime import datetime
from pathlib import Path
from urllib.parse import urljoin

from selenium import webdriver
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.common.by import By
from webdriver_manager.chrome import ChromeDriverManager


# Update these values before running if needed.
START_URL = "https://cellphones.com.vn/sforum/tag/Laptop"
CATEGORY_ID = "69de5fb70fe88603040cb62e"
MAX_ARTICLES = 50


def parse_published_at(raw_value: str) -> str:
    value = (raw_value or "").strip()
    if not value:
        return ""

    try:
        dt = datetime.strptime(value, "%d/%m/%Y %H:%M")
        return dt.isoformat()
    except ValueError:
        return value


def extract_article_item(item, base_url: str, category_id: str) -> dict:
    title = ""
    image = ""
    link = ""
    published_at = ""

    title_link_candidates = item.find_elements(
        By.CSS_SELECTOR, "a[href] h3"
    )
    if title_link_candidates:
        title = title_link_candidates[0].text.strip()
        parent_link = title_link_candidates[0].find_element(By.XPATH, "./ancestor::a[1]")
        link = parent_link.get_attribute("href") or ""

    if not link:
        generic_links = item.find_elements(By.CSS_SELECTOR, "a[href]")
        if generic_links:
            link = generic_links[0].get_attribute("href") or ""

    image_elements = item.find_elements(By.CSS_SELECTOR, "a[href] img")
    if image_elements:
        image = image_elements[0].get_attribute("src") or ""

    time_elements = item.find_elements(By.CSS_SELECTOR, "span span")
    for time_el in time_elements:
        text = (time_el.text or "").strip()
        if "/" in text and ":" in text:
            published_at = parse_published_at(text)
            break

    return {
        "name": title,
        "image": image,
        "link": urljoin(base_url, link),
        "categoryId": category_id,
        "publishedAt": published_at,
    }


def click_show_more(driver) -> bool:
    show_more_labels = driver.find_elements(By.CSS_SELECTOR, "span.underline")
    for label in show_more_labels:
        if (label.text or "").strip().lower() == "xem thêm":
            try:
                driver.execute_script("arguments[0].click();", label)
                return True
            except Exception:
                return False
    return False


def crawl_articles(start_url: str, category_id: str, max_articles: int) -> list[dict]:
    driver = webdriver.Chrome(service=Service(ChromeDriverManager().install()))
    crawled_items: list[dict] = []
    seen_links = set()

    try:
        driver.get(start_url)
        time.sleep(4)

        while len(crawled_items) < max_articles:
            containers = driver.find_elements(
                By.CSS_SELECTOR,
                ".flex.w-full.flex-col.gap-\\[10px\\].w800\\:gap-\\[25px\\]",
            )
            if not containers:
                break

            items = containers[0].find_elements(
                By.CSS_SELECTOR, "div.relative.flex.items-start.justify-between"
            )
            for item in items:
                article = extract_article_item(item, start_url, category_id)
                article_link = article.get("link", "").strip()
                if not article_link or article_link in seen_links:
                    continue

                seen_links.add(article_link)
                crawled_items.append(article)

                if len(crawled_items) >= max_articles:
                    break

            if len(crawled_items) >= max_articles:
                break

            clicked = click_show_more(driver)
            if not clicked:
                break
            time.sleep(2)

    finally:
        driver.quit()

    return crawled_items


def main() -> None:
    articles = crawl_articles(START_URL, CATEGORY_ID, MAX_ARTICLES)

    result_dir = Path(__file__).resolve().parent / "result"
    result_dir.mkdir(parents=True, exist_ok=True)
    result_path = result_dir / "article_data.json"

    with result_path.open("w", encoding="utf-8") as outfile:
        json.dump(articles, outfile, ensure_ascii=False, indent=2)

    print(f"Crawled {len(articles)} articles")
    print(f"Saved to: {result_path}")


if __name__ == "__main__":
    main()
