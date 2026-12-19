package com.example.cartService.service;

import com.example.cartService.dto.*;

public interface CartService {
    CartResponse getCart(String userId);

    CartResponse addItem(String userId, AddItemRequest request);

    CartResponse updateItem(String userId, String itemId, UpdateItemRequest request);

    void removeItem(String userId, String itemId);

    void clearCart(String userId);

    CartResponse applyVoucher(String userId, ApplyVoucherRequest request);

    void removeVoucher(String userId);

    CartResponse selectShippingAddress(String userId, SelectAddressRequest request);

    CheckoutPreviewResponse previewCheckout(String userId);

    // Guest cart
    CartResponse getGuestCart(String cartToken);

    CartResponse addItemToGuestCart(String cartToken, AddItemRequest request);

    void mergeGuestCartToUser(String cartToken, String userId);

    CartResponse mergeFromGuest(String userId, String guestId);

    // Internal APIs
    void lockCartForCheckout(String userId);

    void releaseCartLock(String userId);

    CartSnapshotResponse getCartSnapshot(String userId);

    void removePurchasedItems(String userId, java.util.List<String> skus);
}
