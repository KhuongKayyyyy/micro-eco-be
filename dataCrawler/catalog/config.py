"""What to crawl on cellphones.com.vn.

Each category = one ROOT category in Mongo (product_category.parentId = null).
Each source = one listing page on cellphones:
    url    : listing page (brand page or collection page)
    brand  : brand name if the page is a brand page; None -> brand detected from product name
    sub    : sub-category / collection name (stored in product.subCategoryIds); None = only root
    limit  : max products from this page (None = all, after clicking the "show more" button until it disappears)

A product found on several pages is crawled once; its subCategoryIds are merged.
URLs were taken from the cellphones menu on 2026-12-16. If a page returns 404 the crawler logs it and continues.
"""
B = "https://cellphones.com.vn"

CATEGORIES = {
    "phone": {
        "root": "Phone",
        "sources": [
            *[{"url": f"{B}/mobile/{slug}.html", "brand": brand, "limit": 150} for slug, brand in [
                ("apple", "Apple"), ("samsung", "Samsung"), ("xiaomi", "Xiaomi"), ("oppo", "Oppo"),
                ("tecno", "Tecno"), ("honor", "Honor"), ("nubia", "Nubia"), ("sony", "Sony"), ("nokia", "Nokia"),
                ("infinix", "Infinix"), ("nothing-phone", "Nothing"), ("masstel", "Masstel"), ("realme", "Realme"),
                ("huawei", "Huawei"), ("meizu", "Meizu"), ("vivo", "Vivo"), ("oneplus", "OnePlus"), ("asus", "Asus"),
                ("itel", "Itel"), ("tcl", "TCL")]],
            *[{"url": f"{B}/mobile/{slug}.html", "sub": sub, "limit": 100} for slug, sub in [
                ("ai", "AI Phone"), ("dien-thoai-gaming", "Gaming Phone"), ("dien-thoai-pin-trau", "Long-lasting battery Phone"),
                ("dien-thoai-chup-anh-quay-phim", "Camera Phone"), ("dien-thoai-pho-thong", "Basics Phone")]],
            # filter pages linked from the mobile page (mobile/dien-thoai-5g.html and -gap.html do not exist)
            {"url": f"{B}/bo-loc/dien-thoai-5g", "sub": "5G Phone", "limit": 100},
            {"url": f"{B}/bo-loc/dien-thoai-man-hinh-gap-moi-nhat", "sub": "Foldable Phone", "limit": 100},
            {"url": f"{B}/mobile/samsung/galaxy-z/z8-series.html", "sub": "Foldable Phone"},
            {"url": f"{B}/mobile/apple/iphone-duo.html", "sub": "Foldable Phone"},
        ],
    },
    "laptop": {
        "root": "Laptop",
        "sources": [
            *[{"url": f"{B}/laptop/{slug}.html", "brand": brand} for slug, brand in [
                ("mac", "Apple"), ("asus", "Asus"), ("lenovo", "Lenovo"), ("dell", "Dell"), ("hp", "HP"),
                ("acer", "Acer"), ("msi", "MSI"), ("gigabyte", "Gigabyte"),
                ("surface", "Microsoft"), ("thunderobot", "Thunderobot")]],
            # lg / masstel / colorful: brand pages exist but have 0 products (2026-12-16)
            *[{"url": f"{B}/laptop/{slug}.html", "sub": sub} for slug, sub in [
                ("gaming", "Gaming"), ("van-phong", "Office"), ("sinh-vien", "Student"),
                ("do-hoa", "Graphics - Techinal"), ("mong-nhe", "Thin & Light"), ("ai", "AI"),
                ("cam-ung", "Touchscreen")]],
        ],
    },
    "tablet": {
        "root": "Tablet",
        "sources": [
            *[{"url": f"{B}/tablet/{slug}.html", "brand": brand} for slug, brand in [
                ("ipad", "Apple"), ("samsung", "Samsung"), ("xiaomi", "Xiaomi"), ("lenovo", "Lenovo"),
                ("huawei", "Huawei"), ("honor", "Honor"), ("oppo", "Oppo"), ("nubia", "Nubia"),
                ("teclast", "Teclast"), ("alldocube", "Alldocube")]],
            {"url": f"{B}/tablet/may-doc-sach.html", "sub": "eBook"},
            {"url": f"{B}/tablet/ai.html", "sub": "With AI"},
        ],
    },
    "smartwatch": {
        "root": "Smartwatch",
        "sources": [
            *[{"url": f"{B}/do-choi-cong-nghe/{slug}.html", "brand": brand} for slug, brand in [
                ("apple-watch", "Apple"), ("samsung", "Samsung"), ("xiaomi", "Xiaomi"), ("huawei", "Huawei"),
                ("garmin", "Garmin"), ("amazfit", "Amazfit"), ("coros", "Coros"), ("suunto", "Suunto"),
                ("oppo", "Oppo"), ("kieslect", "Kieslect"), ("mibro", "Mibro"), ("kospet", "Kospet"),
                ("masstel", "Masstel"), ("black-shark", "Black Shark"), ("viettel", "Viettel"),
                ("wonlex", "Wonlex"), ("myalo", "Myalo"), ("goly", "Goly")]],
            # imoo: page has 0 products (2026-12-16)
            *[{"url": f"{B}/do-choi-cong-nghe/{slug}.html", "sub": sub} for slug, sub in [
                ("dong-ho-the-thao", "Sport"), ("dong-ho-dinh-vi-tre-em", "Kid"),
                ("dong-ho-do-huyet-ap", "Health"), ("vong-tay-thong-minh", "Smartband"),
                ("dong-ho-thong-minh-chong-nuoc", "Water resistant"),
                ("dong-ho-thong-minh-nghe-goi", "Phone-call")]],
        ],
    },
    "sound": {
        "root": "Sound",
        "sources": [
            {"url": f"{B}/thiet-bi-am-thanh/tai-nghe.html", "sub": "Headphone", "limit": 200},
            {"url": f"{B}/thiet-bi-am-thanh/loa.html", "sub": "Speaker", "limit": 150},
            {"url": f"{B}/thiet-bi-am-thanh/micro.html", "sub": "Microphone", "limit": 60},
            {"url": f"{B}/thiet-bi-am-thanh/micro-thu-am.html", "sub": "Microphone", "limit": 60},
            {"url": f"{B}/thiet-bi-am-thanh/dau-nghe-nhac.html", "sub": "Turntable", "limit": 40},
        ],
    },
    "camera": {
        "root": "Camera",
        "sources": [
            {"url": f"{B}/phu-kien/camera/an-ninh.html", "sub": "Security", "limit": 100},
            {"url": f"{B}/phu-kien/camera/hanh-trinh/action-camera.html", "sub": "Action Camera", "limit": 80},
            {"url": f"{B}/phu-kien/camera/hanh-trinh/dashcam.html", "sub": "Dashcam", "limit": 60},
            {"url": f"{B}/phu-kien/camera/hanh-trinh.html", "limit": 60},
            {"url": f"{B}/phu-kien/camera/gimbal.html", "sub": "Gimbal", "limit": 60},
            {"url": f"{B}/phu-kien/camera/tripod.html", "sub": "Tripod", "limit": 40},
            {"url": f"{B}/phu-kien/camera.html", "limit": 100},
            {"url": f"{B}/flycam.html", "sub": "Flycam", "limit": 60},
            {"url": f"{B}/may-anh.html", "sub": "Photo Shoot", "limit": 80},
        ],
    },
    "accessory": {
        "root": "Accessory",
        "sources": [
            {"url": f"{B}/phu-kien/sac-dien-thoai.html", "sub": "Charger & Cable", "limit": 120},
            {"url": f"{B}/phu-kien/pin-du-phong.html", "sub": "Power Bank", "limit": 80},
            {"url": f"{B}/phu-kien/bao-da-op-lung.html", "sub": "Case", "limit": 80},
            {"url": f"{B}/phu-kien/dan-man-hinh.html", "sub": "Screen Protector", "limit": 60},
            {"url": f"{B}/phu-kien/chuot-ban-phim-may-tinh.html", "sub": "Mouse & Keyboard", "limit": 100},
            {"url": f"{B}/phu-kien/balo-tui-chong-soc-laptop.html", "sub": "Laptop Bag", "limit": 50},
            {"url": f"{B}/phu-kien/but-cam-ung.html", "sub": "Stylus", "limit": 40},
        ],
    },
}

# Used when a source has no brand: first match (case-insensitive, whole word) in the product name.
KNOWN_BRANDS = [
    "Apple", "Samsung", "Xiaomi", "Oppo", "Vivo", "Realme", "Honor", "Huawei", "Nokia", "Sony", "Asus", "Lenovo",
    "Dell", "HP", "Acer", "MSI", "Gigabyte", "LG", "Microsoft", "Masstel", "Garmin", "Amazfit", "Coros", "Suunto",
    "Kieslect", "Mibro", "imoo", "Kospet", "JBL", "Marshall", "Bose", "Sennheiser", "Beats", "Soundpeats", "Anker",
    "Soundcore", "Baseus", "Ugreen", "Aukey", "Cuktech", "Belkin", "Mophie", "Energizer", "Logitech", "Razer",
    "Rapoo", "Dareu", "E-Dra", "Akko", "Philips", "Yamaha", "Edifier", "Harman Kardon", "Bang & Olufsen",
    "Audio-Technica", "Boya", "Rode", "Saramonic", "Shure", "DJI", "GoPro", "Insta360", "Akaso", "Imou", "Ezviz",
    "TP-Link", "Tapo", "Dahua", "Kindle", "Boox", "Nothing", "OnePlus", "Tecno", "Infinix", "Nubia", "Meizu",
    "Teclast", "Alldocube", "Black Shark", "Viettel", "Wonlex", "Myalo", "Goly", "Canon", "Nikon", "Fujifilm", "Kodak", "Ricoh", "SJCAM", "Shokz", "Zhiyun", "Hohem", "Feiyu", "Acnos", "TEAC", "Mi", "Redmi", "Pitaka", "Mipow", "Zagg", "Spigen", "Uniq", "Native Union",
]
BRAND_ALIASES = {"Mi": "Xiaomi", "Redmi": "Xiaomi", "Soundcore": "Anker", "Tapo": "TP-Link", "Airpods": "Apple",
                 "iPad": "Apple", "MacBook": "Apple", "iPhone": "Apple"}
