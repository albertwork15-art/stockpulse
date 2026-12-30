package com.stockpulse.exception;

public class InsufficientStockException extends RuntimeException {

    private final Long productId;
    private final String sku;
    private final int availableStock;
    private final int requestedQuantity;

    public InsufficientStockException(Long productId, String sku, int availableStock, int requestedQuantity) {
        super("Stock insuficiente para " + sku + ": disponible=" + availableStock + ", solicitado=" + requestedQuantity);
        this.productId = productId;
        this.sku = sku;
        this.availableStock = availableStock;
        this.requestedQuantity = requestedQuantity;
    }

    public Long getProductId() {
        return productId;
    }

    public String getSku() {
        return sku;
    }

    public int getAvailableStock() {
        return availableStock;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }
}
