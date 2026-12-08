import { CurrencyPipe, DatePipe, TitleCasePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  CheckoutApiService,
  ethAmountToWei,
  OrderReceipt,
  PaymentConfig,
  PaymentMethod,
} from './checkout/checkout-api.service';
import { Product, ProductApiService } from './products/product-api.service';

declare global {
  interface Window {
    ethereum?: {
      request(options: { method: string; params?: unknown }): Promise<unknown>;
    };
  }
}

interface CartLine {
  product: Product;
  quantity: number;
}

interface WalletSession {
  provider: NonNullable<Window['ethereum']>;
  account: string;
}

@Component({
  imports: [CurrencyPipe, DatePipe, FormsModule, TitleCasePipe],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App implements OnInit {
  private readonly productApi = inject(ProductApiService);
  private readonly checkoutApi = inject(CheckoutApiService);
  private readonly cartStorageKey = 'forma-cart';

  readonly products = signal<Product[]>([]);
  readonly isLoading = signal(true);
  readonly errorMessage = signal('');
  readonly searchQuery = signal('');
  readonly selectedCategory = signal('All');
  readonly cart = signal<CartLine[]>([]);
  readonly isBagOpen = signal(false);
  readonly isSubmitting = signal(false);
  readonly checkoutError = signal('');
  readonly metaMaskInstallRequired = signal(false);
  readonly checkoutNotice = signal('');
  readonly paymentConfig = signal<PaymentConfig | null>(null);
  readonly receipt = signal<OrderReceipt | null>(null);
  customerName = '';
  customerEmail = '';
  shippingAddress = '';
  readonly paymentMethod = signal<PaymentMethod>('stripe');
  readonly categories = ['All', 'Home', 'Lighting', 'Decor', 'Kitchen', 'Textiles'];
  readonly bagCount = computed(() => this.cart().reduce((count, item) => count + item.quantity, 0));
  readonly cartSubtotal = computed(() =>
    this.cart().reduce((subtotal, item) => subtotal + item.product.price * item.quantity, 0),
  );
  readonly estimatedShipping = computed(() =>
    this.cartSubtotal() >= 100 || this.cartSubtotal() === 0 ? 0 : 8,
  );
  readonly estimatedTotal = computed(() => this.cartSubtotal() + this.estimatedShipping());
  readonly paymentAvailable = computed(() => {
    const config = this.paymentConfig();
    return this.paymentMethod() === 'stripe' ? config?.stripeEnabled === true : config?.walletEnabled === true;
  });

  readonly filteredProducts = computed(() => {
    const category = this.selectedCategory();
    const query = this.searchQuery().trim().toLowerCase();

    return this.products().filter((product) => {
      const matchesCategory = category === 'All' || product.category === category;
      const matchesQuery =
        !query ||
        `${product.name} ${product.description} ${product.category}`.toLowerCase().includes(query);

      return matchesCategory && matchesQuery;
    });
  });

  ngOnInit(): void {
    this.loadProducts();
    this.loadPaymentConfig();
    this.restoreOrderFromUrl();
  }

  loadProducts(): void {
    this.isLoading.set(true);
    this.errorMessage.set('');

    this.productApi.getProducts().subscribe({
      next: (products) => {
        this.products.set(products);
        this.restoreCart(products);
        this.isLoading.set(false);
      },
      error: () => {
        this.errorMessage.set('We could not load the collection. Please try again.');
        this.isLoading.set(false);
      },
    });
  }

  setSearchQuery(value: string): void {
    this.searchQuery.set(value);
  }

  selectCategory(category: string): void {
    this.selectedCategory.set(category);
  }

  addProductToBag(product: Product): void {
    this.cart.update((items) => {
      const existing = items.find((item) => item.product.id === product.id);
      if (existing) {
        return items.map((item) =>
          item.product.id === product.id
            ? { ...item, quantity: Math.min(item.quantity + 1, 20) }
            : item,
        );
      }
      return [...items, { product, quantity: 1 }];
    });
    this.persistCart();
    this.checkoutNotice.set(`${product.name} added to your bag.`);
  }

  updateQuantity(productId: string, quantity: number): void {
    if (quantity < 1) {
      this.removeFromBag(productId);
      return;
    }
    this.cart.update((items) =>
      items.map((item) =>
        item.product.id === productId ? { ...item, quantity: Math.min(quantity, 20) } : item,
      ),
    );
    this.persistCart();
  }

  removeFromBag(productId: string): void {
    this.cart.update((items) => items.filter((item) => item.product.id !== productId));
    this.persistCart();
  }

  openBag(): void {
    this.receipt.set(null);
    this.checkoutError.set('');
    this.metaMaskInstallRequired.set(false);
    this.checkoutNotice.set('');
    this.isBagOpen.set(true);
  }

  closeBag(): void {
    this.isBagOpen.set(false);
  }

  setPaymentMethod(method: PaymentMethod): void {
    this.paymentMethod.set(method);
    this.checkoutError.set('');
    this.metaMaskInstallRequired.set(false);
  }

  submitCheckout(): void {
    const config = this.paymentConfig();
    if (!config || !this.paymentAvailable()) {
      this.checkoutError.set('That payment method is not configured yet.');
      return;
    }
    if (this.cart().length === 0) {
      this.checkoutError.set('Your bag is empty.');
      return;
    }

    this.checkoutError.set('');
    this.checkoutNotice.set('');
    this.metaMaskInstallRequired.set(false);
    this.isSubmitting.set(true);
    if (this.paymentMethod() === 'wallet') {
      const provider = window.ethereum;
      if (!provider) {
        this.isSubmitting.set(false);
        this.metaMaskInstallRequired.set(true);
        this.checkoutError.set('MetaMask is not detected. Install it to pay with your wallet.');
        return;
      }
      void this.connectWalletAndCreateOrder(provider, config);
      return;
    }

    this.createOrder(config);
  }

  private createOrder(config: PaymentConfig, wallet?: WalletSession): void {
    this.checkoutApi.createOrder({
      customerName: this.customerName.trim(),
      customerEmail: this.customerEmail.trim(),
      shippingAddress: this.shippingAddress.trim(),
      paymentMethod: wallet ? 'wallet' : 'stripe',
      items: this.cart().map(({ product, quantity }) => ({ slug: product.slug, quantity })),
    }).subscribe({
      next: (result) => {
        if (wallet) {
          void this.payWithWallet(result.order, config, wallet);
          return;
        }
        if (result.order.paymentMethod === 'stripe') {
          if (!result.checkoutUrl) {
            this.isSubmitting.set(false);
            this.checkoutError.set('Stripe did not provide a checkout link. Your order is still pending.');
            return;
          }
          this.persistCart();
          window.location.assign(result.checkoutUrl);
          return;
        }
        this.isSubmitting.set(false);
        this.checkoutError.set('The server returned an unexpected payment method.');
      },
      error: (error: unknown) => {
        this.isSubmitting.set(false);
        this.checkoutError.set(this.getErrorMessage(error, 'We could not start checkout.'));
      },
    });
  }

  private async connectWalletAndCreateOrder(
    provider: NonNullable<Window['ethereum']>,
    config: PaymentConfig,
  ): Promise<void> {
    try {
      const accounts = await provider.request({ method: 'eth_requestAccounts' });
      if (!Array.isArray(accounts) || typeof accounts[0] !== 'string' || accounts[0].length === 0) {
        throw new Error('MetaMask did not provide an account.');
      }
      this.createOrder(config, { provider, account: accounts[0] });
    } catch (error: unknown) {
      this.isSubmitting.set(false);
      this.checkoutError.set(this.getWalletErrorMessage(error, 'Wallet connection was not completed.'));
    }
  }

  closeReceipt(): void {
    this.receipt.set(null);
    this.isBagOpen.set(false);
    this.checkoutError.set('');
    this.checkoutNotice.set('');
    window.history.replaceState({}, '', window.location.pathname);
  }

  printReceipt(): void {
    window.print();
  }

  private loadPaymentConfig(): void {
    this.checkoutApi.getPaymentConfig().subscribe({
      next: (config) => {
        this.paymentConfig.set(config);
        if (!config.stripeEnabled && config.walletEnabled) {
          this.paymentMethod.set('wallet');
        }
      },
      error: (error: unknown) => {
        this.checkoutError.set(this.getErrorMessage(error, 'Payment options could not be loaded.'));
      },
    });
  }

  private restoreOrderFromUrl(): void {
    const params = new URLSearchParams(window.location.search);
    const orderNumber = params.get('order');
    if (!orderNumber) {
      return;
    }
    const sessionId = params.get('session_id');
    if (sessionId) {
      this.checkoutApi.confirmStripePayment(orderNumber, sessionId).subscribe({
        next: (order) => this.showReceipt(order, 'Payment confirmed. Your order is on its way.'),
        error: (error: unknown) => {
          this.checkoutError.set(this.getErrorMessage(error, 'Stripe could not confirm this payment.'));
          this.loadOrder(orderNumber);
        },
      });
      return;
    }
    if (params.get('checkout') === 'cancelled') {
      this.checkoutNotice.set('Checkout was cancelled. Your bag is ready if you would like to try again.');
    }
    this.loadOrder(orderNumber);
  }

  private loadOrder(orderNumber: string): void {
    this.checkoutApi.getOrder(orderNumber).subscribe({
      next: (order) => this.showReceipt(order, this.checkoutNotice()),
      error: (error: unknown) => {
        this.checkoutError.set(this.getErrorMessage(error, 'We could not load that order.'));
      },
    });
  }

  private async payWithWallet(order: OrderReceipt, config: PaymentConfig, wallet: WalletSession): Promise<void> {
    const { provider, account } = wallet;
    try {
      const chainId = `0x${config.chainId.toString(16)}`;
      const currentChainId = await provider.request({ method: 'eth_chainId' });
      if (typeof currentChainId !== 'string') {
        throw new Error('MetaMask did not return the active network.');
      }
      if (currentChainId.toLowerCase() !== chainId.toLowerCase()) {
        await this.switchToConfiguredNetwork(provider, config, chainId);
      }
      if (order.cryptoAmount === null) {
        throw new Error('The server did not provide a wallet payment amount.');
      }
      const transactionHash = await provider.request({
        method: 'eth_sendTransaction',
        params: [{
          from: account,
          to: config.receiverAddress,
          value: `0x${ethAmountToWei(order.cryptoAmount).toString(16)}`,
        }],
      });
      if (typeof transactionHash !== 'string') {
        throw new Error('MetaMask did not return a transaction reference.');
      }
      this.checkoutApi.confirmWalletPayment(order.orderNumber, transactionHash).subscribe({
        next: (paidOrder) => {
          this.isSubmitting.set(false);
          this.showReceipt(
            paidOrder,
            config.chainId === 11155111
              ? 'Wallet payment confirmed on Sepolia testnet.'
              : 'Wallet payment confirmed on the local test chain.',
          );
        },
        error: (error: unknown) => {
          this.isSubmitting.set(false);
          this.checkoutError.set(this.getErrorMessage(error, 'The wallet transaction could not be confirmed.'));
        },
      });
    } catch (error: unknown) {
      this.isSubmitting.set(false);
      this.checkoutError.set(this.getWalletErrorMessage(error, 'Wallet checkout was not completed.'));
    }
  }

  private async switchToConfiguredNetwork(
    provider: NonNullable<Window['ethereum']>,
    config: PaymentConfig,
    chainId: string,
  ): Promise<void> {
    try {
      await provider.request({ method: 'wallet_switchEthereumChain', params: [{ chainId }] });
    } catch (error: unknown) {
      if (!this.isUnknownChainError(error)) {
        throw error;
      }
      await provider.request({
        method: 'wallet_addEthereumChain',
        params: [{
          chainId,
          chainName: config.chainId === 11155111 ? 'Sepolia' : 'Ganache Local',
          nativeCurrency: { name: 'Ether', symbol: 'ETH', decimals: 18 },
          rpcUrls: [config.walletRpcUrl],
        }],
      });
    }
  }

  private isUnknownChainError(error: unknown): boolean {
    return typeof error === 'object'
      && error !== null
      && 'code' in error
      && error.code === 4902;
  }

  private getWalletErrorMessage(error: unknown, fallback: string): string {
    if (
      typeof error === 'object'
      && error !== null
      && 'code' in error
      && error.code === 4001
    ) {
      return 'The MetaMask request was cancelled. Approve it in your wallet to continue.';
    }
    return this.getErrorMessage(error, fallback);
  }

  private showReceipt(order: OrderReceipt, notice: string): void {
    this.receipt.set(order);
    this.isBagOpen.set(true);
    this.checkoutError.set('');
    this.metaMaskInstallRequired.set(false);
    this.checkoutNotice.set(notice);
    if (order.paymentStatus === 'paid') {
      this.cart.set([]);
      this.persistCart();
    }
  }

  private restoreCart(products: Product[]): void {
    let savedCart: string | null;
    try {
      savedCart = sessionStorage.getItem(this.cartStorageKey);
    } catch (error: unknown) {
      this.checkoutNotice.set(this.getErrorMessage(error, 'Your saved bag is not available in this browser.'));
      return;
    }
    if (!savedCart) {
      return;
    }
    try {
      const entries: unknown = JSON.parse(savedCart);
      if (!Array.isArray(entries)) {
        throw new Error('Saved cart must be a list.');
      }
      const restored = entries.flatMap((entry): CartLine[] => {
        if (
          typeof entry !== 'object'
          || entry === null
          || !('slug' in entry)
          || !('quantity' in entry)
          || typeof entry.slug !== 'string'
          || typeof entry.quantity !== 'number'
          || !Number.isInteger(entry.quantity)
          || entry.quantity < 1
        ) {
          return [];
        }
        const product = products.find((candidate) => candidate.slug === entry.slug);
        return product ? [{ product, quantity: Math.min(entry.quantity, 20) }] : [];
      });
      this.cart.set(restored);
    } catch (error: unknown) {
      try {
        sessionStorage.removeItem(this.cartStorageKey);
      } catch (storageError: unknown) {
        this.checkoutNotice.set(this.getErrorMessage(storageError, 'Your saved bag could not be cleared.'));
        return;
      }
      this.checkoutNotice.set(this.getErrorMessage(error, 'Your saved bag could not be restored, so it was cleared.'));
    }
  }

  private persistCart(): void {
    const snapshot = this.cart().map(({ product, quantity }) => ({ slug: product.slug, quantity }));
    try {
      if (snapshot.length === 0) {
        sessionStorage.removeItem(this.cartStorageKey);
        return;
      }
      sessionStorage.setItem(this.cartStorageKey, JSON.stringify(snapshot));
    } catch (error: unknown) {
      this.checkoutNotice.set(this.getErrorMessage(error, 'Your bag could not be saved in this browser session.'));
    }
  }

  private getErrorMessage(error: unknown, fallback: string): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 0) {
        return 'The server could not be reached. Check that the backend is running and try again.';
      }
      const body = error.error as { detail?: unknown; message?: unknown } | null;
      if (typeof body?.detail === 'string') {
        return body.detail;
      }
      if (typeof body?.message === 'string') {
        return body.message;
      }
    }
    if (error instanceof Error && error.message) {
      return error.message;
    }
    return fallback;
  }
}
