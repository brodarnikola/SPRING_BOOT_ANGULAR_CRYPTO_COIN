import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';

import { ExchangeRateAnalyticsComponent } from './exchange-rate-analytics.component';

describe('ExchangeRateAnalyticsComponent', () => {
  let component: ExchangeRateAnalyticsComponent;
  let fixture: ComponentFixture<ExchangeRateAnalyticsComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ExchangeRateAnalyticsComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()]
    })
    .compileComponents();

    fixture = TestBed.createComponent(ExchangeRateAnalyticsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  describe('pagination', () => {
    let http: HttpTestingController;

    beforeEach(() => {
      http = TestBed.inject(HttpTestingController);
    });

    // The API counts pages from 0; the page number shown to the user starts at 1.
    function respondToPage(apiPage: string, totalPages = 25): void {
      const request = http.expectOne(req => req.url.endsWith('/exchange-rates-paginated'));
      expect(request.request.params.get('page')).toBe(apiPage);
      request.flush({ content: [], totalElements: totalPages * 30, totalPages, size: 30, number: +apiPage });
    }

    it('should load the first API page and show every page', () => {
      respondToPage('0');

      expect(component.currentPage).toBe(1);
      expect(component.totalPages).toBe(25);
    });

    it('should load the last API page', () => {
      respondToPage('0');

      component.goToLastPage();

      respondToPage('24');
      expect(component.currentPage).toBe(25);
    });

    it('should stay on page 1 when there are no results', () => {
      respondToPage('0', 0);

      component.goToLastPage();

      respondToPage('0', 0);
      expect(component.currentPage).toBe(1);
    });
  });
});
