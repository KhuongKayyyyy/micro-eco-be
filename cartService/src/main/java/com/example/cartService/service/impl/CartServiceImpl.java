package com.example.cartService.service.impl;

import com.example.cartService.client.ProductClient;
import com.example.cartService.client.dto.ProductSnapshot;
import com.example.cartService.dto.*;
import com.example.cartService.entity.Cart;
import com.example.cartService.exception.CartLockedException;
import com.example.cartService.exception.CartNotFoundException;
import com.example.cartService.exception.ItemNotFoundException;
import com.example.cartService.repository.CartRepository;
import com.example.cartService.service.CartService;
import com.example.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {
    private final CartRepository cartRepository;
    private final ProductClient productClient;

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
        cart.setUpdatedAt(LocalDateTime.now());
        return toResponse(cartRepository.save(cart));
    }

    @Override
    public CartResponse updateItem(String userId, String itemId, UpdateItemRequest request) {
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

        cart.setUpdatedAt(LocalDateTime.now());
        return toResponse(cartRepository.save(cart));
    }

    @Override
    public void removeItem(String userId, String itemId) {
        Cart cart = getOrCreateCart(userId);
        checkCartNotLocked(cart);

        cart.getItems().removeIf(item -> item.getItemId().equals(itemId));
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

        validateVoucher(request.getVoucherCode(), cart);
        cart.setVoucherCode(request.getVoucherCode());
        cart.setVoucherDiscount(calculateVoucherDiscount(cart, request.getVoucherCode()));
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
                .total(subtotal.subtract(voucherDiscount).add(shippingFee))
                .shippingAddress(resolveShippingAddress(cart))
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

        Cart userCart = getOrCreateCart(userId);

        for (Cart.CartItem guestItem : guestCart.getItems()) {
            Cart.CartItem existingItem = userCart.getItems().stream()
                    .filter(item -> item.getProductId().equals(guestItem.getProductId())
                            && Objects.equals(item.getSku(), guestItem.getSku()))
                    .findFirst()
                    .orElse(null);

            if (existingItem != null) {
                existingItem.setQuantity(existingItem.getQuantity() + guestItem.getQuantity());
            } else {
                guestItem.setItemId(UUID.randomUUID().toString());
                userCart.getItems().add(guestItem);
            }
        }

        userCart.setUpdatedAt(LocalDateTime.now());
        cartRepository.save(userCart);
        cartRepository.delete(guestCart);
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

    private void validateVoucher(String voucherCode, Cart cart) {
        if (voucherCode == null || voucherCode.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Voucher code is required");
        }
        if (!voucherCode.startsWith("SAVE") && !voucherCode.startsWith("WELCOME")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Voucher code is invalid");
        }
    }

    private BigDecimal calculateVoucherDiscount(Cart cart, String voucherCode) {
        BigDecimal subtotal = cart.getItems().stream()
                .filter(item -> Boolean.TRUE.equals(item.getSelected()))
                .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (voucherCode.startsWith("SAVE")) {
            return subtotal.multiply(BigDecimal.valueOf(0.10));
        }
        return BigDecimal.valueOf(50000);
    }

    private CheckoutPreviewResponse.AddressInfo resolveShippingAddress(Cart cart) {
        if (cart.getSelectedAddressId() == null) {
            return null;
        }
        return CheckoutPreviewResponse.AddressInfo.builder()
                .addressId(cart.getSelectedAddressId())
                .fullName("Selected address")
                .phone(null)
                .fullAddress("Address " + cart.getSelectedAddressId())
                .build();
    }

    private CartResponse toResponse(Cart cart) {
        List<CartResponse.CartItemResponse> items = cart.getItems().stream()
                .map(item -> CartResponse.CartItemResponse.builder()
                        .itemId(item.getItemId())
                        .productId(item.getProductId())
                        .sku(item.getSku())
                        .productName(item.getProductName())
                        .thumbnail(item.getThumbnail())
                        .unitPrice(item.getUnitPrice())
                        .quantity(item.getQuantity())
                        .lineTotal(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                        .selected(item.getSelected())
                        .inStock(Boolean.TRUE.equals(item.getSelected()) && item.getUnitPrice() != null)
                        .build())
                .toList();

        BigDecimal subtotal = items.stream()
                .filter(CartResponse.CartItemResponse::getSelected)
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
                .total(subtotal.subtract(voucherDiscount))
                .selectedAddressId(cart.getSelectedAddressId())
                .locked(cart.getLocked())
                .build();
    }
}
