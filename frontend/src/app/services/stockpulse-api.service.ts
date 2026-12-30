import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { OrderRecord, Product, SimulationReport } from '../models/stockpulse.models';

@Injectable({ providedIn: 'root' })
export class StockPulseApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1';

  getProducts(): Observable<Product[]> {
    return this.http.get<Product[]>(`${this.baseUrl}/products`);
  }

  resetStock(): Observable<Product[]> {
    return this.http.post<Product[]>(`${this.baseUrl}/products/reset`, {});
  }

  getRecentOrders(): Observable<OrderRecord[]> {
    return this.http.get<OrderRecord[]>(`${this.baseUrl}/orders`);
  }

  placeOrder(productId: number, quantity: number, idempotencyKey: string): Observable<OrderRecord> {
    const headers = new HttpHeaders({ 'Idempotency-Key': idempotencyKey });
    return this.http.post<OrderRecord>(
      `${this.baseUrl}/orders`,
      { productId, quantity },
      { headers }
    );
  }

  runFlashSale(productId: number, concurrentBuyers: number): Observable<SimulationReport> {
    return this.http.post<SimulationReport>(`${this.baseUrl}/simulator/flash-sale`, {
      productId,
      concurrentBuyers
    });
  }
}
