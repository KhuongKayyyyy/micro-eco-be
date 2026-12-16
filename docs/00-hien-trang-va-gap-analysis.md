# Hien trang source code va gap can bo sung

## Hien trang repo
- Dang tach thanh nhieu service rieng: `productService`, `userService`, `cartService`, `orderService`, `shippingService`, `reviewService`, `searchService`, `notificationService`, `analyticsService`.
- Moi `productService` da co API business tuong doi ro (product, brand, category, article).
- Cac service con lai hien moi o muc skeleton (chu yeu co class `*Application`), chua co API nghiep vu chinh.

## Gap lon de thanh e-commerce hoan chinh
1. Thieu **paymentService** (thanh toan) va **inventoryService** (ton kho) - 2 service bat buoc cho don hang that.
2. Chua co **api-gateway**, **service discovery**, **config server**, **message broker**.
3. Chua co luong lien thong day du tu browse -> cart -> checkout -> payment -> shipping -> notification.
4. Chua co chuan cho rate limiting, redis caching/session/cart lock, event contract.

## Muc tieu thiet ke bo sung
- Thiet ke lai API theo chuan portfolio production-like.
- Bo endpoint day du cho tung service.
- Chuan hoa giao tiep sync/async giua cac service.
- Chot strategy Redis + rate limit + reliability pattern.
