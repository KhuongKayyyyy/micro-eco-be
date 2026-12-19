package com.example.userService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Address embedded inside a {@link User} document.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Address {
    private String id;
    private String recipientName;
    private String phone;
    private String line1;
    private String ward;
    private String district;
    private String city;
    private boolean defaultAddress;
    /** Null on legacy documents; treated as HOME when read. */
    private AddressType type;
}
