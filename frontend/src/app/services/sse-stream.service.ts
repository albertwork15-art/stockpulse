import { Injectable, NgZone, OnDestroy, inject, signal } from '@angular/core';
import { StockEvent } from '../models/stockpulse.models';

@Injectable({ providedIn: 'root' })
export class SseStreamService implements OnDestroy {
  private readonly ngZone = inject(NgZone);
  private eventSource: EventSource | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;

  readonly connected = signal(false);
  readonly events = signal<StockEvent[]>([]);

  connect(onStockEvent: (event: StockEvent) => void): void {
    this.disconnect();

    this.ngZone.runOutsideAngular(() => {
      const source = new EventSource('/api/v1/events/stream');
      this.eventSource = source;

      source.addEventListener('connected', (msg: MessageEvent) => {
        const parsed = JSON.parse(msg.data) as StockEvent;
        this.ngZone.run(() => {
          this.connected.set(true);
          this.prependEvent(parsed);
        });
      });

      source.addEventListener('stock-event', (msg: MessageEvent) => {
        const parsed = JSON.parse(msg.data) as StockEvent;
        this.ngZone.run(() => {
          this.prependEvent(parsed);
          onStockEvent(parsed);
        });
      });

      source.onerror = () => {
        this.ngZone.run(() => this.connected.set(false));
        source.close();
        this.reconnectTimer = setTimeout(() => this.connect(onStockEvent), 3000);
      };
    });
  }

  disconnect(): void {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    if (this.eventSource) {
      this.eventSource.close();
      this.eventSource = null;
    }
    this.connected.set(false);
  }

  ngOnDestroy(): void {
    this.disconnect();
  }

  private prependEvent(event: StockEvent): void {
    this.events.update((current) => [event, ...current].slice(0, 40));
  }
}
