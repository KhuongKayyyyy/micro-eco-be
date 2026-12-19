package com.example.productService.controller;

import com.example.productService.dto.product.*;
import com.example.productService.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Product", description = "Products: create, update, delete, search, filter, compare, suggest")
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {
    private final ProductService productService;

    @Operation(summary = "Create a product", description = "brandId and categoryId must exist. Optional: listPrice (original price before discount), subCategoryIds, variants (sku, type CONFIG|COLOR, price).")
    @PostMapping
    public ProductCreateResponse create(@RequestBody @Valid ProductRequest request) {
        return productService.create(request);
    }

    @Operation(summary = "List all products (summary)", description = "Not paginated. Use /search for filtering and pagination.")
    @GetMapping
    public List<ProductSummaryResponse> getAll() {
        return productService.getAll();
    }

    @Operation(summary = "Highest price", description = "Highest selling price, optionally filtered by brandId and/or categoryId. Used to build the price range slider.")
    @GetMapping("/highest-price")
    public Long getHighestPrice(@Parameter(description = "Filter by brand") @RequestParam(required = false) String brandId,
                                @Parameter(description = "Filter by category") @RequestParam(required = false) String categoryId) {
        return productService.getHighestPrice(brandId, categoryId);
    }

    @Operation(summary = "Search and filter products", description = "Filter by keyword (name, case- and accent-insensitive), categoryId (root or sub-category), brandId, price range, RAM, chipset, storage... Multiple attribute values are comma-separated (OR). Supports pagination and sorting (sortBy, sortDirection asc|desc).")
    @GetMapping("/search")
    public Page<ProductSummaryResponse> search(@ParameterObject @Valid @ModelAttribute ProductFilterRequest request) {
        return productService.search(request);
    }

    @Operation(summary = "Search suggestions", description = "Up to 10 products whose name contains the keyword (case- and accent-insensitive). Each item carries id, text, thumbnail, price, listPrice and the sku of the cheapest SKU.")
    @GetMapping("/suggest")
    public SearchSuggestResponse suggest(@Parameter(description = "Keyword", example = "iphone") @RequestParam String keyword) {
        return productService.suggest(keyword);
    }

    @Operation(summary = "Compare products", description = "Pass 2 to 3 distinct ids: ?ids=a&ids=b or ?ids=a,b. All products must share the same root category. Returns products in the order of ids with price, listPrice, categoryId, SKUs (sku, color, price, stockQuantity) and specifications. 400 if fewer than 2 or more than 3 ids or categories differ; 404 if an id is unknown.")
    @GetMapping("/compare")
    public ProductCompareResponse compare(@Parameter(description = "Product ids") @RequestParam List<String> ids) {
        return productService.compare(ids);
    }

    @Operation(summary = "Configurations of a model by product name",
            description = "Returns all configurations (e.g. 256GB / 512GB / 1TB) sharing the groupKey of the product with this exact name, ordered by price. Used by the storage selector of micro-eco-ui.")
    @GetMapping("/storage-variants")
    public List<ProductResponse> getStorageVariants(@Parameter(description = "Exact product name") @RequestParam String name) {
        return productService.getConfigsByName(name);
    }

    @Operation(summary = "Configurations of a model",
            description = "All products sharing the groupKey of this product (this one included), ordered by price.")
    @GetMapping("/{id}/configs")
    public List<ProductResponse> getConfigs(@Parameter(description = "Product id") @PathVariable String id) {
        return productService.getConfigs(id);
    }

    @Operation(summary = "Get a product by id", description = "Includes brand, category, attributes and variants.")
    @GetMapping("/{id}")
    public ProductResponse getById(@Parameter(description = "Id (ObjectId)") @PathVariable String id) {
        return productService.getById(id);
    }

    @Operation(summary = "Product detail (PDP)", description = "Sale price, list price, discount percent, stock, rating (mocked for now), variants with additionalPrice.")
    @GetMapping("/{id}/detail")
    public ProductDetailResponse getDetailById(@Parameter(description = "Id (ObjectId)") @PathVariable String id) {
        return productService.getDetailById(id);
    }

    @Operation(summary = "Update a product", description = "Replaces all product fields.")
    @PutMapping("/{id}")
    public ProductResponse update(@Parameter(description = "Id (ObjectId)") @PathVariable String id,
                                  @RequestBody @Valid ProductRequest request) {
        return productService.update(id, request);
    }

    @Operation(summary = "Change product status", description = "status: ACTIVE | INACTIVE | DISCONTINUED.")
    @PatchMapping("/{id}/status")
    public void updateStatus(@Parameter(description = "Id (ObjectId)") @PathVariable String id,
                             @RequestBody @Valid ProductStatusUpdateRequest request) {
        productService.updateStatus(id, request.getStatus());
    }

    @Operation(summary = "Delete a product")
    @DeleteMapping("/{id}")
    public void delete(@Parameter(description = "Id (ObjectId)") @PathVariable String id) {
        productService.delete(id);
    }
}

