package com.example.cartService.service.impl;

import com.example.cartService.client.InventoryClient;
import com.example.cartService.client.ProductClient;
import com.example.cartService.client.UserClient;
import com.example.cartService.client.dto.ProductSnapshot;
import com.example.cartService.client.dto.StockBatchRequest;
import com.example.cartService.client.dto.StockBatchResponse;
import com.example.cartService.client.dto.UserAddress;
import com.example.cartService.dto.*;
import com.example.cartService.entity.Cart;
import com.example.cartService.exception.CartLockedException;
import com.example.cartService.exception.CartNotFoundException;
import com.example.cartService.exception.ItemNotFoundException;
import com.example.cartService.repository.CartRepository;
import com.example.cartService.service.CartService;
import com.example.shared.exception.ForbiddenException;
import com.example.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {
    private static final Logger log = LoggerFactory.getLogger(CartServiceImpl.class);
    private static final String GUEST_PREFIX = "GUEST_";
    private static final BigDecimal WELCOME_DISCOUNT = BigDecimal.valueOf(50000);
    private static final BigDecimal SAVE_RATE = new BigDecimal("0.10");

    private final CartRepository cartRepository;
    private final ProductClient productClient;
    private final InventoryClient inventoryClient;
    private final UserClient userClient;

    @Override
    public CartResponse getCart(String userId) {
        Cart cart = getOrCreateCart(userId);
        return toResponse(cart);
    }

    @Override
    public CartResponse addItem(String userId, AddItemRequest request) {
        Cart cart = getOrCreateCart(userId);
        checkCartNotLocked(cart);
        addOrIncrementItem(cart, request);
        recomputeVoucher(cart);
        cart.setUpdatedAt(LocalDateTime.now());
        return toResponse(cartRepository.save(cart));
    }

    @Override
    public CartResponse updateItem(String userId, String itemId, UpdateItemRequest request) {
        if (request.getQuantity() == null && request.getSelected() == null) {
            throw new ValidationException("Either quantity or selected is required");
        }
        if (request.getQuantity() != null && request.getQuantity() < 1) {
            throw new ValidationException("Quantity must be at least 1");
        }
        Cart cart = getOrCreateCart(userId);
        checkCartNotLocked(cart);

        Cart.CartItem item = findItem(cart, itemId);
        if (request.getQuantity() != null) {
            ProductSnapshot snapshot = productClient.getSkuSnapshot(item.getSku());
            applySnapshot(item, snapshot);
            item.setQuantity(request.getQuantity());
        }
        if (request.getSelected() != null) {
            item.setSelected(request.getSelected());
        }

        recomputeVoucher(cart);
        cart.setUpdatedAt(LocalDateTime.now());
        return toResponse(cartRepository.save(cart));
    }

    @Override
    public void removeItem(String userId, String itemId) {
        Cart cart = getOrCreateCart(userId);
        checkCartNotLocked(cart);

        boolean removed = cart.getItems().removeIf(item -> item.getItemId().equals(itemId));
        if (!removed) {
            throw new ItemNotFoundException(itemId);
        }
        recomputeVoucher(cart);
        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);
    }


    @Override
    public void clearCart(String userId) {
        Cart cart = getOrCreateCart(userId);
        checkCartNotLocked(cart);

        cart.getItems().clear();
        cart.setVoucherCode(null);
        cart.setVoucherDiscount(null);
        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);
    }

    @Override
    public CartResponse applyVoucher(String userId, ApplyVoucherRequest request) {
        Cart cart = getOrCreateCart(userId);
        checkCartNotLocked(cart);

        validateVoucher(request.getVoucherCode());
        cart.setVoucherCode(request.getVoucherCode());
        recomputeVoucher(cart);
        cart.setUpdatedAt(LocalDateTime.now());

        return toResponse(cartRepository.save(cart));
    }

    @Override
    public void removeVoucher(String userId) {
        Cart cart = getOrCreateCart(userId);
        checkCartNotLocked(cart);

        cart.setVoucherCode(null);
        cart.setVoucherDiscount(null);
        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);
    }

    @Override
    public CartResponse selectShippingAddress(String userId, SelectAddressRequest request) {
        Cart cart = getOrCreateCart(userId);

        cart.setSelectedAddressId(request.getAddressId());
        cart.setUpdatedAt(LocalDateTime.now());

        return toResponse(cartRepository.save(cart));
    }

    @Override
    public CheckoutPreviewResponse previewCheckout(String userId) {
        Cart cart = getOrCreateCart(userId);

        List<CheckoutPreviewResponse.CheckoutItem> items = cart.getItems().stream()
                .filter(Cart.CartItem::getSelected)
                .map(item -> CheckoutPreviewResponse.CheckoutItem.builder()
                        .productId(item.getProductId())
                        .sku(item.getSku())
                        .productName(item.getProductName())
                        .thumbnail(item.getThumbnail())
                        .unitPrice(item.getUnitPrice())
                        .quantity(item.getQuantity())
                        .lineTotal(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                        .build())
                .toList();

        BigDecimal subtotal = items.stream()
                .map(CheckoutPreviewResponse.CheckoutItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal voucherDiscount = cart.getVoucherDiscount() != null ? cart.getVoucherDiscount() : BigDecimal.ZERO;
        BigDecimal shippingFee = BigDecimal.valueOf(30000); // Mock shipping fee

        return CheckoutPreviewResponse.builder()
                .cartId(cart.getId())
                .items(items)
                .subtotal(subtotal)
                .voucherDiscount(voucherDiscount)
                .shippingFee(shippingFee)
                .total(subtotal.subtract(voucherDiscount).max(BigDecimal.ZERO).add(shippingFee))
                .shippingAddress(resolveShippingAddress(cart, userId))
                .build();
    }

    @Override
    public CartResponse getGuestCart(String cartToken) {
        Cart cart = cartRepository.findByGuestToken(cartToken)
                .orElseGet(() -> createGuestCart(cartToken));
        return toResponse(cart);
    }

    @Override
    public CartResponse addItemToGuestCart(String cartToken, AddItemRequest request) {
        Cart cart = cartRepository.findByGuestToken(cartToken)
                .orElseGet(() -> createGuestCart(cartToken));
        addOrIncrementItem(cart, request);
        cart.setUpdatedAt(LocalDateTime.now());

        return toResponse(cartRepository.save(cart));
    }

    @Override
    public void mergeGuestCartToUser(String cartToken, String userId) {
        Cart guestCart = cartRepository.findByGuestToken(cartToken).orElse(null);
        if (guestCart == null || guestCart.getItems().isEmpty()) {
            return;
        }
        mergeInto(getOrCreateCart(userId), guestCart);
    }

    @Override
    public CartResponse mergeFromGuest(String userId, String guestId) {
        if (userId == null || userId.startsWith(GUEST_PREFIX)) {
            throw new ForbiddenException("A signed-in USER account is required to merge a guest cart");
        }
        if (guestId == null || !guestId.startsWith(GUEST_PREFIX) || guestId.length() == GUEST_PREFIX.length()) {
            throw new ValidationException("guestId must be a guest user id starting with " + GUEST_PREFIX);
        }
        Cart guestCart = cartRepository.findByUserId(guestId).orElse(null);
        if (guestCart == null) {
            // Already merged or never existed: repeating the call is harmless
            return toResponse(getOrCreateCart(userId));
        }
        return toResponse(mergeInto(getOrCreateCart(userId), guestCart));
    }

    /** Merges the guest lines into the user cart by SKU (quantities are summed), then deletes the guest cart. */
    private Cart mergeInto(Cart userCart, Cart guestCart) {
        checkCartNotLocked(userCart);
        for (Cart.CartItem guestItem : guestCart.getItems()) {
            Cart.CartItem existingItem = userCart.getItems().stream()
                    .filter(item -> sameLine(item, guestItem))
                    .findFirst()
                    .orElse(null);

            if (existingItem != null) {
                existingItem.setQuantity(existingItem.getQuantity() + guestItem.getQuantity());
                existingItem.setSelected(Boolean.TRUE.equals(existingItem.getSelected())
                        || Boolean.TRUE.equals(guestItem.getSelected()));
            } else {
                guestItem.setItemId(UUID.randomUUID().toString());
                userCart.getItems().add(guestItem);
            }
        }
        recomputeVoucher(userCart);
        userCart.setUpdatedAt(LocalDateTime.now());
        Cart saved = cartRepository.save(userCart);
        cartRepository.delete(guestCart);
        return saved;
    }

    private static boolean sameLine(Cart.CartItem a, Cart.CartItem b) {
        if (a.getSku() != null || b.getSku() != null) {
            return Objects.equals(a.getSku(), b.getSku());
        }
        return Objects.equals(a.getProductId(), b.getProductId());
    }

    @Override
    public void removePurchasedItems(String userId, List<String> skus) {
        Cart cart = cartRepository.findByUserId(userId).orElse(null);
        if (cart == null || skus == null || skus.isEmpty()) {
            return;
        }
        Set<String> purchased = new HashSet<>(skus);
        cart.getItems().removeIf(item -> Boolean.TRUE.equals(item.getSelected()) && purchased.contains(item.getSku()));
        cart.setVoucherCode(null);
        recomputeVoucher(cart);
        cart.setLocked(false);
        cart.setLockedAt(null);
        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);
    }

    @Override
    public void lockCartForCheckout(String userId) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new CartNotFoundException(userId));

        cart.setLocked(true);
        cart.setLockedAt(LocalDateTime.now());
        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);
    }

    @Override
    public void releaseCartLock(String userId) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new CartNotFoundException(userId));

        cart.setLocked(false);
        cart.setLockedAt(null);
        cart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(cart);
    }

    @Override
    public CartSnapshotResponse getCartSnapshot(String userId) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new CartNotFoundException(userId));

        List<CartSnapshotResponse.SnapshotItem> items = cart.getItems().stream()
                .filter(Cart.CartItem::getSelected)
                .map(item -> CartSnapshotResponse.SnapshotItem.builder()
                        .productId(item.getProductId())
                        .sku(item.getSku())
                        .productName(item.getProductName())
                        .thumbnail(item.getThumbnail())
                        .unitPrice(item.getUnitPrice())
                        .quantity(item.getQuantity())
                        .lineTotal(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                        .build())
                .toList();

        BigDecimal subtotal = items.stream()
                .map(CartSnapshotResponse.SnapshotItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal voucherDiscount = cart.getVoucherDiscount() != null ? cart.getVoucherDiscount() : BigDecimal.ZERO;

        return CartSnapshotResponse.builder()
                .cartId(cart.getId())
                .userId(cart.getUserId())
                .items(items)
                .subtotal(subtotal)
                .voucherCode(cart.getVoucherCode())
                .voucherDiscount(voucherDiscount)
                .total(subtotal.subtract(voucherDiscount))
                .selectedAddressId(cart.getSelectedAddressId())
                .build();
    }

    private Cart getOrCreateCart(String userId) {
        return cartRepository.findByUserId(userId)
                .orElseGet(() -> {
                    Cart newCart = Cart.builder()
                            .userId(userId)
                            .items(new ArrayList<>())
                            .locked(false)
                            .createdAt(LocalDateTime.now())
                            .updatedAt(LocalDateTime.now())
                            .build();
                    return cartRepository.save(newCart);
                });
    }

    private Cart createGuestCart(String cartToken) {
        Cart cart = Cart.builder()
                .guestToken(cartToken)
                .items(new ArrayList<>())
                .locked(false)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        return cartRepository.save(cart);
    }

    private void checkCartNotLocked(Cart cart) {
        if (Boolean.TRUE.equals(cart.getLocked())) {
            throw new CartLockedException(cart.getUserId());
        }
    }

    private Cart.CartItem findItem(Cart cart, String itemId) {
        return cart.getItems().stream()
                .filter(item -> item.getItemId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ItemNotFoundException(itemId));
    }

    private ProductSnapshot resolveSnapshot(AddItemRequest request) {
        if (request.getSku() == null || request.getSku().isBlank()) {
            return productClient.getProductSnapshot(request.getProductId());
        }
        ProductSnapshot snapshot = productClient.getSkuSnapshot(request.getSku());
        if (snapshot.getProductId() != null && !snapshot.getProductId().equals(request.getProductId())) {
            throw new ValidationException("SKU " + request.getSku() + " does not belong to product " + request.getProductId());
        }
        return snapshot;
    }

    private void applySnapshot(Cart.CartItem item, ProductSnapshot snapshot) {
        item.setSku(snapshot.getSku());
        item.setProductName(snapshot.getName());
        item.setThumbnail(snapshot.getThumbnail());
        item.setUnitPrice(snapshot.getSalePrice());
    }

    private void addOrIncrementItem(Cart cart, AddItemRequest request) {
        ProductSnapshot snapshot = resolveSnapshot(request);
        Cart.CartItem existing = cart.getItems().stream()
                .filter(item -> Objects.equals(item.getSku(), snapshot.getSku()))
                .findFirst()
                .orElse(null);

        if (existing != null) {
            applySnapshot(existing, snapshot);
            existing.setQuantity(existing.getQuantity() + request.getQuantity());
            return;
        }
        Cart.CartItem newItem = Cart.CartItem.builder()
                .itemId(UUID.randomUUID().toString())
                .productId(request.getProductId())
                .quantity(request.getQuantity())
                .selected(true)
                .addedAt(LocalDateTime.now())
                .build();
        applySnapshot(newItem, snapshot);
        cart.getItems().add(newItem);
    }

    private void validateVoucher(String voucherCode) {
        if (voucherCode == null || voucherCode.isBlank()) {
            throw new ValidationException("Voucher code is required");
        }
        if (!voucherCode.startsWith("SAVE") && !voucherCode.startsWith("WELCOME")) {
            throw new ValidationException("Voucher code is invalid");
        }
    }

    /**
     * Voucher rules: SAVE* = 10% of the selected subtotal, WELCOME* = flat 50000.
     * The discount never exceeds the subtotal, so the total cannot go below zero.
     */
    public static BigDecimal computeVoucherDiscount(String voucherCode, BigDecimal subtotal) {
        if (voucherCode == null || voucherCode.isBlank() || subtotal == null || subtotal.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal discount;
        if (voucherCode.startsWith("SAVE")) {
            discount = subtotal.multiply(SAVE_RATE).setScale(0, RoundingMode.HALF_UP);
        } else if (voucherCode.startsWith("WELCOME")) {
            discount = WELCOME_DISCOUNT;
        } else {
            return BigDecimal.ZERO;
        }
        return discount.min(subtotal);
    }

    private static BigDecimal selectedSubtotal(Cart cart) {
        return cart.getItems().stream()
                .filter(item -> Boolean.TRUE.equals(item.getSelected()) && item.getUnitPrice() != null)
                .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Recomputes the stored voucher discount from the stored voucher code after any cart change. */
    private void recomputeVoucher(Cart cart) {
        if (cart.getVoucherCode() == null || cart.getVoucherCode().isBlank()) {
            cart.setVoucherCode(null);
            cart.setVoucherDiscount(null);
            return;
        }
        cart.setVoucherDiscount(computeVoucherDiscount(cart.getVoucherCode(), selectedSubtotal(cart)));
    }

    private CheckoutPreviewResponse.AddressInfo resolveShippingAddress(Cart cart, String userId) {
        String addressId = cart.getSelectedAddressId();
        if (addressId == null) {
            return null;
        }
        UserAddress address = null;
        try {
            List<UserAddress> addresses = userClient.getAddresses(userId);
            address = addresses == null ? null : addresses.stream()
                    .filter(a -> addressId.equals(a.getId()))
                    .findFirst()
                    .orElse(null);
        } catch (RuntimeException e) {
            log.warn("Could not load addresses of user {}: {}", userId, e.toString());
        }
        if (address == null) {
            return CheckoutPreviewResponse.AddressInfo.builder().addressId(addressId).build();
        }
        String fullAddress = java.util.stream.Stream.of(address.getLine1(), address.getWard(), address.getDistrict(), address.getCity())
                .filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining(", "));
        return CheckoutPreviewResponse.AddressInfo.builder()
                .addressId(addressId)
                .fullName(address.getRecipientName())
                .phone(address.getPhone())
                .fullAddress(fullAddress)
                .line1(address.getLine1())
                .ward(address.getWard())
                .district(address.getDistrict())
                .city(address.getCity())
                .build();
    }

    /** Available units per SKU, or null when the inventory service cannot be reached. */
    private Map<String, Integer> loadStock(List<Cart.CartItem> items) {
        List<String> skus = items.stream().map(Cart.CartItem::getSku).filter(Objects::nonNull).distinct().toList();
        if (skus.isEmpty()) {
            return Map.of();
        }
        try {
            StockBatchResponse response = inventoryClient.getStockBatch(new StockBatchRequest(skus));
            if (response == null || response.getItems() == null) {
                return null;
            }
            Map<String, Integer> stock = new HashMap<>();
            for (StockBatchResponse.StockItem stockItem : response.getItems()) {
                stock.put(stockItem.getSku(), stockItem.getAvailableQuantity());
            }
            return stock;
        } catch (RuntimeException e) {
            log.warn("Could not load stock for cart items: {}", e.toString());
            return null;
        }
    }

    private CartResponse toResponse(Cart cart) {
        Map<String, Integer> stock = loadStock(cart.getItems());
        List<CartResponse.CartItemResponse> items = cart.getItems().stream()
                .map(item -> {
                    Integer available = stock == null ? null : stock.get(item.getSku());
                    if (stock != null && available == null) {
                        available = 0;
                    }
                    return CartResponse.CartItemResponse.builder()
                            .itemId(item.getItemId())
                            .productId(item.getProductId())
                            .sku(item.getSku())
                            .productName(item.getProductName())
                            .thumbnail(item.getThumbnail())
                            .unitPrice(item.getUnitPrice())
                            .quantity(item.getQuantity())
                            .lineTotal(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                            .selected(item.getSelected())
                            .availableQuantity(available)
                            .inStock(available == null ? null : available >= item.getQuantity())
                            .build();
                })
                .toList();

        BigDecimal subtotal = items.stream()
                .filter(i -> Boolean.TRUE.equals(i.getSelected()))
                .map(CartResponse.CartItemResponse::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal voucherDiscount = cart.getVoucherDiscount() != null ? cart.getVoucherDiscount() : BigDecimal.ZERO;

        return CartResponse.builder()
                .cartId(cart.getId())
                .userId(cart.getUserId())
                .items(items)
                .totalItems(items.size())
                .subtotal(subtotal)
                .voucherCode(cart.getVoucherCode())
                .voucherDiscount(voucherDiscount)
                .total(subtotal.subtract(voucherDiscount).max(BigDecimal.ZERO))
                .selectedAddressId(cart.getSelectedAddressId())
                .locked(cart.getLocked())
                .build();
    }
}
