from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.chrome.service import Service
from webdriver_manager.chrome import ChromeDriverManager
import time
import json
import os
import re

driver = webdriver.Chrome(service=Service(ChromeDriverManager().install()))

# Change this value before crawling if needed.
categoryId = "69ce6550be33ad534a0a9bff"
stop_image_url = "https://media-asset.cellphones.com.vn/banner_items/01KMZ33CTZCKSAT7T1BNSNV1JM.webp"
brand_file_path = os.path.join(os.path.dirname(__file__), "input", "micro-eco.brand.json")
test_limit_per_brand = None

with open(brand_file_path, "r", encoding="utf-8") as brand_file:
    brands = json.load(brand_file)

data = []
list_failed_cases = []


def crawl_detail(driver, url):
    driver.get(url)
    time.sleep(5)

    # 📸 images
    images = driver.find_elements(By.CSS_SELECTOR, ".swiper-slide img")
    stop_image_url = "https://media-asset.cellphones.com.vn/banner_items/01KMZ33CTZCKSAT7T1BNSNV1JM.webp"
    image_urls = []
    for img in images:
        src = img.get_attribute("src")
        if not src:
            continue
        if src == stop_image_url:
            break
        image_urls.append(src)

    # 🔘 click technical button
    try:
        btn = driver.find_element(By.CSS_SELECTOR, ".button__show-modal-technical")
        driver.execute_script("arguments[0].click();", btn)
        time.sleep(2)
    except:
        pass

    attributes = []

    sections = driver.find_elements(By.CSS_SELECTOR, ".technical-content-section")

    for section in sections:
        try:
            section_title = section.find_element(By.CSS_SELECTOR, ".title").text

            rows = section.find_elements(By.CSS_SELECTOR, ".technical-content-item")

            for row in rows:
                key = row.find_elements(By.TAG_NAME, "td")[0].text
                value = row.find_elements(By.TAG_NAME, "td")[1].text

                attributes.append({
                    "group": section_title,   # 👈 type/group
                    "name": key,
                    "value": value
                })
        except:
            continue

    variants = []
    variant_items = driver.find_elements(
        By.CSS_SELECTOR,
        ".box-product-variants .list-variants .item-variant"
    )
    for variant in variant_items:
        try:
            variant_name_elements = variant.find_elements(By.CSS_SELECTOR, ".item-variant-name")
            variant_price_elements = variant.find_elements(By.CSS_SELECTOR, ".item-variant-price")
            variant_image_elements = variant.find_elements(By.CSS_SELECTOR, "a.button__change-color img")

            variant_name = (
                variant_name_elements[0].text.strip()
                if variant_name_elements and variant_name_elements[0].text
                else ""
            )
            variant_price = (
                variant_price_elements[0].text.strip()
                if variant_price_elements and variant_price_elements[0].text
                else ""
            )
            variant_image = (
                variant_image_elements[0].get_attribute("src")
                if variant_image_elements
                else ""
            )

            if not variant_name and not variant_price and not variant_image:
                continue

            variants.append({
                "name": variant_name,
                "price": variant_price,
                "image": variant_image
            })
        except Exception:
            continue

    videos = []
    ignored_video_urls = {
        "https://www.youtube.com/@CellphoneSOfficial"
    }
    has_video_elements = driver.find_elements(
        By.CSS_SELECTOR,
        ".swiper-slide.ksp-thumbs.button__view-gallery-vid"
    )
    if has_video_elements:
        candidate_video_elements = driver.find_elements(
            By.CSS_SELECTOR,
            ".video-thumbnail-wrapper a, .video-thumbnail-wrapper [data-src], "
            ".video-thumbnail-wrapper [data-video-url], iframe[src*='youtube'], "
            "a[href*='youtube.com'], a[href*='youtu.be']"
        )
        video_urls = []
        for element in candidate_video_elements:
            possible_url = (
                element.get_attribute("href")
                or element.get_attribute("data-src")
                or element.get_attribute("data-video-url")
                or element.get_attribute("src")
                or ""
            ).strip()
            if not possible_url:
                continue
            if "youtube.com" in possible_url or "youtu.be" in possible_url:
                video_urls.append(possible_url)

        # Fallback: derive youtube links from thumbnail URLs.
        video_thumbnail_images = driver.find_elements(
            By.CSS_SELECTOR,
            ".video-thumbnail-wrapper .video-thumbnail"
        )
        for thumbnail in video_thumbnail_images:
            thumbnail_url = thumbnail.get_attribute("src") or ""
            if not thumbnail_url:
                continue

            match = re.search(r"/vi/([^/]+)/", thumbnail_url)
            if match:
                video_urls.append(f"https://www.youtube.com/watch?v={match.group(1)}")

        seen_urls = set()
        for video_url in video_urls:
            normalized_url = video_url
            short_match = re.search(r"youtu\.be/([^?&/]+)", video_url)
            embed_match = re.search(r"youtube\.com/embed/([^?&/]+)", video_url)
            watch_match = re.search(r"[?&]v=([^?&/]+)", video_url)
            if short_match:
                normalized_url = f"https://www.youtube.com/watch?v={short_match.group(1)}"
            elif embed_match:
                normalized_url = f"https://www.youtube.com/watch?v={embed_match.group(1)}"
            elif watch_match:
                normalized_url = f"https://www.youtube.com/watch?v={watch_match.group(1)}"

            if normalized_url in ignored_video_urls:
                continue

            if normalized_url in seen_urls:
                continue

            seen_urls.add(normalized_url)
            videos.append({
                "url": normalized_url
            })

    return {
        "images": image_urls,
        "attributes": attributes,
        "variants": variants,
        "videos": videos
    }


full_data = []
detail_failed_cases = []

for brand in brands:
    brand_id = brand.get("_id", {}).get("$oid", "")
    brand_url = brand.get("link", "")

    if not brand_id or not brand_url:
        list_failed_cases.append({
            "stage": "brand_input",
            "case": str(brand),
            "reason": "Missing brand _id.$oid or link"
        })
        continue

    try:
        driver.get(brand_url)
        time.sleep(5)

        while True:
            show_more_buttons = driver.find_elements(
                By.CSS_SELECTOR,
                "a.button.btn-show-more.button__show-more-product"
            )
            if not show_more_buttons:
                break
            try:
                driver.execute_script("arguments[0].click();", show_more_buttons[0])
                time.sleep(2)
            except Exception:
                break

        products = driver.find_elements(By.CSS_SELECTOR, ".product-info-container.product-item")
        current_brand_data = []

        for idx, p in enumerate(products, start=1):
            if test_limit_per_brand is not None and len(current_brand_data) >= test_limit_per_brand:
                break
            try:
                name = p.find_element(By.CSS_SELECTOR, ".product__name h3").text
                price = p.find_element(By.CSS_SELECTOR, ".product__price--show").text
                link = p.find_element(By.CSS_SELECTOR, "a.product__link").get_attribute("href")
                image = p.find_element(By.CSS_SELECTOR, ".product__img").get_attribute("src")

                if image == stop_image_url:
                    print(f"Stop listing crawl at product index {idx} for brand {brand_id}.")
                    break

                description_elements = p.find_elements(
                    By.CSS_SELECTOR,
                    "p.product__more-info__item.notification.is-danger.is-light"
                )
                description = (
                    description_elements[0].text.strip()
                    if description_elements and description_elements[0].text
                    else ""
                )

                item = {
                    "name": name,
                    "price": price,
                    "link": link,
                    "image": image,
                    "description": description,
                    "brandId": brand_id,
                    "categoryId": categoryId
                }
                current_brand_data.append(item)
                data.append(item)
            except Exception as error:
                list_failed_cases.append({
                    "stage": "listing",
                    "case": f"Brand {brand_id} - Product index {idx}",
                    "reason": str(error)
                })
                continue

        for idx, item in enumerate(current_brand_data, start=1):
            try:
                detail = crawl_detail(driver, item["link"])
                item["images"] = detail["images"]
                item["attributes"] = detail["attributes"]
                item["variants"] = detail["variants"]
                item["videos"] = detail["videos"]
                full_data.append(item)
            except Exception as error:
                detail_failed_cases.append({
                    "stage": "detail",
                    "case": item.get("link", f"Brand {brand_id} - Detail index {idx}"),
                    "reason": str(error)
                })
    except Exception as error:
        list_failed_cases.append({
            "stage": "brand_page",
            "case": brand_url,
            "reason": str(error)
        })

print(full_data)

result_dir = os.path.join(os.path.dirname(__file__), "result")
os.makedirs(result_dir, exist_ok=True)

output_data_path = os.path.join(result_dir, "product_crawl_data.json")
with open(output_data_path, "w", encoding="utf-8") as output_file:
    json.dump(full_data, output_file, ensure_ascii=False, indent=2)

total_listing = len(data) + len(list_failed_cases)
passed_listing = len(data)
failed_listing = len(list_failed_cases)

total_detail = len(data)
passed_detail = len(full_data)
failed_detail = len(detail_failed_cases)

listing_pass_percent = (passed_listing / total_listing * 100) if total_listing else 0
detail_pass_percent = (passed_detail / total_detail * 100) if total_detail else 0

log_data = {
    "summary": {
        "listing": {
            "total_cases": total_listing,
            "pass_cases": passed_listing,
            "fail_cases": failed_listing,
            "pass_percent": round(listing_pass_percent, 2)
        },
        "detail": {
            "total_cases": total_detail,
            "pass_cases": passed_detail,
            "fail_cases": failed_detail,
            "pass_percent": round(detail_pass_percent, 2)
        },
        "overall": {
            "total_cases": total_listing + total_detail,
            "pass_cases": passed_listing + passed_detail,
            "fail_cases": failed_listing + failed_detail,
            "pass_percent": round(
                ((passed_listing + passed_detail) / (total_listing + total_detail) * 100)
                if (total_listing + total_detail)
                else 0,
                2
            )
        }
    },
    "failed_cases": list_failed_cases + detail_failed_cases
}

output_log_path = os.path.join(result_dir, "crawl_log.json")
with open(output_log_path, "w", encoding="utf-8") as log_file:
    json.dump(log_data, log_file, ensure_ascii=False, indent=2)

print(f"Saved crawled data to: {output_data_path}")
print(f"Saved crawl log to: {output_log_path}")

driver.quit()