package com.example.inventoryService.controller;

import com.example.inventoryService.exception.InsufficientStockException;
import com.example.inventoryService.exception.InventoryNotFoundException;
import com.example.inventoryService.service.InventoryService;
import com.example.shared.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InternalInventoryControllerErrorTest {

    private final InventoryService service = Mockito.mock(InventoryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new InternalInventoryController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void insufficientStockMapsTo409() throws Exception {
        Mockito.when(service.adjustInventory(eq("sku-1"), any()))
                .thenThrow(new InsufficientStockException("sku-1", 99, 5));

        mvc.perform(patch("/internal/v1/inventory/skus/sku-1/adjust")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adjustmentQuantity\":-99,\"reason\":\"DAMAGE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.error.message").value("Insufficient stock for SKU sku-1. Requested: 99, Available: 5"));
    }

    @Test
    void unknownSkuMapsTo404() throws Exception {
        Mockito.when(service.adjustInventory(eq("nope"), any()))
                .thenThrow(new InventoryNotFoundException("nope"));

        mvc.perform(patch("/internal/v1/inventory/skus/nope/adjust")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adjustmentQuantity\":1,\"reason\":\"IMPORT\"}"))
                .andExpect(status().isNotFound());
    }
}
