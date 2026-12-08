import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type PaymentMethod = 'stripe' | 'wallet';

export interface PaymentConfig {
  stripeEnabled: boolean;
  walletEnabled: boolean;
  chainId: number;
  walletRpcUrl: string;
  receiverAddress: string;
  usdPerEth: number;
}

export interface CreateOrderRequest {
  customerName: string;
  customerEmail: string;
  shippingAddress: string;
  paymentMethod: PaymentMethod;
  items: Array<{ slug: string; quantity: number }>;
}

export interface OrderItem {
  name: string;
  imageUrl: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
}

export interface OrderReceipt {
  orderNumber: string;
  status: string;
  paymentStatus: string;
  paymentMethod: PaymentMethod;
  customerName: string;
  customerEmail: string;
  shippingAddress: string;
  currency: string;
  subtotal: number;
  shippingTotal: number;
  total: number;
  createdAt: string;
  items: OrderItem[];
  paymentReference: string | null;
  cryptoAmount: string | null;
  cryptoCurrency: string | null;
}

export interface CheckoutResult {
  order: OrderReceipt;
  checkoutUrl: string | null;
}

export function ethAmountToWei(amount: string): bigint {
  const match = /^(\d+)(?:\.(\d{1,18}))?$/.exec(amount);
  if (!match) {
    throw new Error('The wallet payment amount is invalid.');
  }
  const whole = BigInt(match[1]);
  const fraction = BigInt((match[2] ?? '').padEnd(18, '0'));
  return whole * 10n ** 18n + fraction;
}

@Injectable({ providedIn: 'root' })
export class CheckoutApiService {
  private readonly http = inject(HttpClient);

  getPaymentConfig(): Observable<PaymentConfig> {
    return this.http.get<PaymentConfig>('/api/payment-config');
  }

  createOrder(request: CreateOrderRequest): Observable<CheckoutResult> {
    return this.http.post<CheckoutResult>('/api/orders', request);
  }

  getOrder(orderNumber: string): Observable<OrderReceipt> {
    return this.http.get<OrderReceipt>(`/api/orders/${encodeURIComponent(orderNumber)}`);
  }

  confirmStripePayment(orderNumber: string, sessionId: string): Observable<OrderReceipt> {
    return this.http.post<OrderReceipt>(
      `/api/orders/${encodeURIComponent(orderNumber)}/stripe/confirm`,
      { sessionId },
    );
  }

  confirmWalletPayment(orderNumber: string, transactionHash: string): Observable<OrderReceipt> {
    return this.http.post<OrderReceipt>(
      `/api/orders/${encodeURIComponent(orderNumber)}/wallet/confirm`,
      { transactionHash },
    );
  }
}
