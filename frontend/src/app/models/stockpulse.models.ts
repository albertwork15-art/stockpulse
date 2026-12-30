export interface Product {
  id: number;
  sku: string;
  name: string;
  price: number;
  stock: number;
  initialStock: number;
  version: number;
  updatedAt: string;
}

export interface OrderRecord {
  id: number;
  idempotencyKey: string;
  productId: number;
  productSku: string;
  quantity: number;
  totalAmount: number;
  status: 'CONFIRMED' | 'OUT_OF_STOCK';
  retries: number;
  replayed: boolean;
  createdAt: string;
}

export interface SimulationReport {
  productId: number;
  productSku: string;
  concurrentBuyers: number;
  confirmedOrders: number;
  rejectedOutOfStock: number;
  optimisticLockRetries: number;
  remainingStock: number;
  elapsedMs: number;
}

export interface StockEvent {
  type: 'STREAM_CONNECTED' | 'ORDER_CONFIRMED' | 'ORDER_REJECTED' | 'IDEMPOTENT_REPLAY' | 'STOCK_RESET' | 'FLASH_SALE_FINISHED';
  productId: number | null;
  productSku: string | null;
  remainingStock: number | null;
  version: number | null;
  message: string;
  timestamp: string;
}
