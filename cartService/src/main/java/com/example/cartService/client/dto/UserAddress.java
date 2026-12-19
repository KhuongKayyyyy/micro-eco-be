package com.example.cartService.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserAddress {
    private String id;
    private String recipientName;
    private String phone;
    private String line1;
    private String ward;
    private String district;
    private String city;
    private boolean defaultAddress;
}
