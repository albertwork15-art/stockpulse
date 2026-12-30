import { CommonModule, CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { OrderRecord, Product, SimulationReport, StockEvent } from './models/stockpulse.models';
import { SseStreamService } from './services/sse-stream.service';
import { StockPulseApiService } from './services/stockpulse-api.service';

interface LastOrderAttempt {
  productId: number;
  productSku: string;
  idempotencyKey: string;
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, CurrencyPipe, DatePipe],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent implements OnInit, OnDestroy {
  private readonly api = inject(StockPulseApiService);
  private readonly sse = inject(SseStreamService);

  readonly products = signal<Product[]>([]);
  readonly orders = signal<OrderRecord[]>([]);
  readonly busy = signal(false);
  readonly lastReport = signal<SimulationReport | null>(null);
  readonly lastAttempt = signal<LastOrderAttempt | null>(null);
  readonly bannerMessage = signal<string | null>(null);
  readonly bannerType = signal<'info' | 'warn' | 'error'>('info');

  readonly sseConnected = this.sse.connected;
  readonly liveEvents = this.sse.events;

  readonly totalStock = computed(() =>
    this.products().reduce((acc, item) => acc + item.stock, 0)
  );
  readonly totalInitialStock = computed(() =>
    this.products().reduce((acc, item) => acc + item.initialStock, 0)
  );
  readonly totalRetries = computed(() =>
    this.orders().reduce((acc, order) => acc + order.retries, 0)
  );

  ngOnInit(): void {
    this.refreshState();
    this.sse.connect((event: StockEvent) => this.handleStreamEvent(event));
  }

  ngOnDestroy(): void {
    this.sse.disconnect();
  }

  orderOne(product: Product): void {
    const key = this.generateKey();
    this.lastAttempt.set({
      productId: product.id,
      productSku: product.sku,
      idempotencyKey: key
    });
    this.submitOrder(product.id, key);
  }

  replayLastIdempotencyKey(): void {
    const attempt = this.lastAttempt();
    if (!attempt) {
      return;
    }
    this.submitOrder(attempt.productId, attempt.idempotencyKey);
  }

  runFlashSale(product: Product, buyers = 25): void {
    this.busy.set(true);
    this.bannerMessage.set(null);

    this.api.runFlashSale(product.id, buyers).subscribe({
      next: (report) => {
        this.lastReport.set(report);
        this.busy.set(false);
        this.refreshState();
      },
      error: (err) => {
        this.busy.set(false);
        this.showBanner(err?.error?.detail ?? 'Error ejecutando la simulacion.', 'error');
      }
    });
  }

  resetStock(): void {
    this.busy.set(true);
    this.api.resetStock().subscribe({
      next: (products) => {
        this.products.set(products);
        this.orders.set([]);
        this.lastReport.set(null);
        this.lastAttempt.set(null);
        this.busy.set(false);
        this.showBanner('Inventario restaurado a su estado inicial.', 'info');
      },
      error: () => {
        this.busy.set(false);
        this.showBanner('No se pudo restaurar el inventario.', 'error');
      }
    });
  }

  stockPercent(product: Product): number {
    if (product.initialStock === 0) {
      return 0;
    }
    return Math.round((product.stock / product.initialStock) * 100);
  }

  private submitOrder(productId: number, idempotencyKey: string): void {
    this.busy.set(true);
    this.api.placeOrder(productId, 1, idempotencyKey).subscribe({
      next: (order) => {
        this.busy.set(false);
        if (order.replayed) {
          this.showBanner(
            `Replay idempotente (200 OK): clave ${order.idempotencyKey} devolvio la orden #${order.id} sin descontar stock.`,
            'warn'
          );
        } else {
          this.showBanner(
            `Orden #${order.id} confirmada (201 Created) con clave ${order.idempotencyKey}.`,
            'info'
          );
        }
        this.refreshState();
      },
      error: (err) => {
        this.busy.set(false);
        this.showBanner(err?.error?.detail ?? 'No se pudo procesar la orden.', 'error');
        this.refreshState();
      }
    });
  }

  private handleStreamEvent(event: StockEvent): void {
    if (event.productId !== null && event.remainingStock !== null) {
      this.products.update((list) =>
        list.map((item) =>
          item.id === event.productId
            ? {
                ...item,
                stock: event.remainingStock ?? item.stock,
                version: event.version ?? item.version
              }
            : item
        )
      );
    }
    if (event.type === 'STOCK_RESET' || event.type === 'FLASH_SALE_FINISHED') {
      this.refreshState();
    }
  }

  private refreshState(): void {
    this.api.getProducts().subscribe((products) => this.products.set(products));
    this.api.getRecentOrders().subscribe((orders) => this.orders.set(orders));
  }

  private showBanner(message: string, type: 'info' | 'warn' | 'error'): void {
    this.bannerType.set(type);
    this.bannerMessage.set(message);
  }

  private generateKey(): string {
    if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
      return crypto.randomUUID();
    }
    return `idem-${Date.now()}-${Math.random().toString(16).slice(2, 10)}`;
  }
}
