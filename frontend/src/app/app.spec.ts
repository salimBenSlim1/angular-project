import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { App } from './app';
import { ethAmountToWei } from './checkout/checkout-api.service';

describe('App', () => {
  let originalEthereum: Window['ethereum'];

  beforeEach(async () => {
    originalEthereum = window.ethereum;
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    })
      .compileComponents();
  });

  describe('wallet amount conversion', () => {
    it('preserves all 18 decimal places when converting ETH to wei', () => {
      expect(ethAmountToWei('0.042666666666666667')).toBe(42666666666666667n);
    });

    it('rejects wallet amounts with more than 18 decimal places', () => {
      expect(() => ethAmountToWei('0.0000000000000000001')).toThrow('The wallet payment amount is invalid.');
    });
  });

  afterEach(() => {
    TestBed.inject(HttpTestingController).verify();
    if (originalEthereum === undefined) {
      Reflect.deleteProperty(window, 'ethereum');
    } else {
      Object.defineProperty(window, 'ethereum', { configurable: true, value: originalEthereum });
    }
  });

  describe('wallet checkout', () => {
    function setupWalletCheckout() {
      const fixture = TestBed.createComponent(App);
      fixture.detectChanges();
      const http = TestBed.inject(HttpTestingController);

      http.expectOne('/api/payment-config').flush({
        stripeEnabled: true,
        walletEnabled: true,
        chainId: 11155111,
        walletRpcUrl: 'https://ethereum-sepolia-rpc.publicnode.com',
        receiverAddress: '0x80aEa3aC927Df7D580a369466A599e6d51b74e63',
        usdPerEth: 3000,
      });
      http.expectOne('/api/products').flush([
        {
          id: 'p-001',
          slug: 'arc-table-lamp',
          name: 'Arc Table Lamp',
          category: 'Lighting',
          description: 'A warm, sculptural glow.',
          price: 128,
          compareAtPrice: null,
          rating: 4.9,
          reviewCount: 128,
          badge: null,
          imageUrl: 'https://example.com/lamp.jpg',
        },
      ]);

      const app = fixture.componentInstance;
      app.addProductToBag(app.products()[0]);
      app.openBag();
      app.setPaymentMethod('wallet');
      fixture.detectChanges();
      return { fixture, http, app };
    }

    it('shows MetaMask installation guidance without creating an order when no wallet is injected', () => {
      Object.defineProperty(window, 'ethereum', { configurable: true, value: undefined });
      const { fixture, http, app } = setupWalletCheckout();

      app.submitCheckout();
      fixture.detectChanges();

      expect(app.checkoutError()).toContain('MetaMask is not detected');
      expect(app.metaMaskInstallRequired()).toBe(true);
      expect(fixture.nativeElement.querySelector('.metamask-install-link')?.getAttribute('href'))
        .toBe('https://metamask.io/download/');
      expect(app.isSubmitting()).toBe(false);
      http.expectNone('/api/orders');
    });

    it('opens the MetaMask account request before starting the server order request', () => {
      const requestedMethods: string[] = [];
      const provider: NonNullable<Window['ethereum']> = {
        request: ({ method }) => {
          requestedMethods.push(method);
          return new Promise<unknown>(() => {});
        },
      };
      Object.defineProperty(window, 'ethereum', { configurable: true, value: provider });
      const { http, app } = setupWalletCheckout();

      app.submitCheckout();

      expect(requestedMethods).toEqual(['eth_requestAccounts']);
      expect(app.isSubmitting()).toBe(true);
      http.expectNone('/api/orders');
    });
  });

  it('renders the storefront and loads products from the catalog API', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    TestBed.inject(HttpTestingController).expectOne('/api/payment-config').flush({
      stripeEnabled: false,
      walletEnabled: false,
      chainId: 1337,
      walletRpcUrl: 'http://127.0.0.1:8546',
      receiverAddress: '',
      usdPerEth: 3000,
    });
    const request = TestBed.inject(HttpTestingController).expectOne('/api/products');
    request.flush([
      {
        id: 'p-001',
        slug: 'arc-table-lamp',
        name: 'Arc Table Lamp',
        category: 'Lighting',
        description: 'A warm, sculptural glow for slow evenings.',
        price: 128,
        compareAtPrice: 156,
        rating: 4.9,
        reviewCount: 128,
        badge: 'Bestseller',
        imageUrl: 'https://example.com/lamp.jpg',
      },
    ]);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('h1')?.textContent).toContain('Make room');
    expect(compiled.querySelector('.product-card h3')?.textContent).toContain('Arc Table Lamp');
  });

  it('shows Stripe test card details only when Stripe test mode is enabled', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);

    http.expectOne('/api/payment-config').flush({
      stripeEnabled: false,
      walletEnabled: false,
      chainId: 1337,
      walletRpcUrl: 'http://127.0.0.1:8546',
      receiverAddress: '',
      usdPerEth: 3000,
    });
    http.expectOne('/api/products').flush([
      {
        id: 'p-001',
        slug: 'arc-table-lamp',
        name: 'Arc Table Lamp',
        category: 'Lighting',
        description: 'A warm, sculptural glow.',
        price: 128,
        compareAtPrice: null,
        rating: 4.9,
        reviewCount: 128,
        badge: null,
        imageUrl: 'https://example.com/lamp.jpg',
      },
    ]);

    const app = fixture.componentInstance;
    app.addProductToBag(app.products()[0]);
    app.openBag();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.payment-test-details')).toBeNull();

    app.paymentConfig.set({
      stripeEnabled: true,
      walletEnabled: false,
      chainId: 1337,
      walletRpcUrl: 'http://127.0.0.1:8546',
      receiverAddress: '',
      usdPerEth: 3000,
    });
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.payment-test-details')?.textContent).toContain(
      '4242 4242 4242 4242',
    );
  });

  it('filters the catalog by selected category', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    TestBed.inject(HttpTestingController).expectOne('/api/payment-config').flush({
      stripeEnabled: false,
      walletEnabled: false,
      chainId: 1337,
      walletRpcUrl: 'http://127.0.0.1:8546',
      receiverAddress: '',
      usdPerEth: 3000,
    });
    TestBed.inject(HttpTestingController).expectOne('/api/products').flush([
      {
        id: 'p-001',
        slug: 'arc-table-lamp',
        name: 'Arc Table Lamp',
        category: 'Lighting',
        description: 'A warm, sculptural glow.',
        price: 128,
        compareAtPrice: null,
        rating: 4.9,
        reviewCount: 128,
        badge: null,
        imageUrl: 'https://example.com/lamp.jpg',
      },
      {
        id: 'p-002',
        slug: 'forma-vase',
        name: 'Forma Vase',
        category: 'Decor',
        description: 'Hand-finished stoneware.',
        price: 64,
        compareAtPrice: null,
        rating: 4.8,
        reviewCount: 86,
        badge: null,
        imageUrl: 'https://example.com/vase.jpg',
      },
    ]);
    fixture.componentInstance.selectCategory('Lighting');
    fixture.detectChanges();

    const cards = fixture.nativeElement.querySelectorAll('.product-card');
    expect(cards.length).toBe(1);
    expect(cards[0].textContent).toContain('Arc Table Lamp');
  });

  it('adds products to the bag and caps each product quantity at twenty', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);

    http.expectOne('/api/payment-config').flush({
      stripeEnabled: false,
      walletEnabled: false,
      chainId: 1337,
      walletRpcUrl: 'http://127.0.0.1:8546',
      receiverAddress: '',
      usdPerEth: 3000,
    });
    http.expectOne('/api/products').flush([
      {
        id: 'p-001',
        slug: 'arc-table-lamp',
        name: 'Arc Table Lamp',
        category: 'Lighting',
        description: 'A warm, sculptural glow.',
        price: 128,
        compareAtPrice: null,
        rating: 4.9,
        reviewCount: 128,
        badge: null,
        imageUrl: 'https://example.com/lamp.jpg',
      },
    ]);

    const product = fixture.componentInstance.products()[0];
    for (let count = 0; count < 22; count++) {
      fixture.componentInstance.addProductToBag(product);
    }

    expect(fixture.componentInstance.bagCount()).toBe(20);
    expect(fixture.componentInstance.cartSubtotal()).toBe(2560);
  });
});
