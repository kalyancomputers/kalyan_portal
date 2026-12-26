import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { of } from 'rxjs';
import { SharedPage } from './shared-page';

describe('shared page', () => {
  for (const mayDownload of [true, false]) {
    it(
      mayDownload ? 'offers Download when allowed' : 'offers no Download for view only',
      async () => {
        TestBed.configureTestingModule({
          providers: [
            provideHttpClient(),
            provideHttpClientTesting(),
            { provide: ActivatedRoute, useValue: { fragment: of('secret') } },
          ],
        });
        const fixture = TestBed.createComponent(SharedPage);
        const server = TestBed.inject(HttpTestingController);
        const page = fixture.nativeElement as HTMLElement;

        const details = server.expectOne('/api/shared-document');
        expect(details.request.body).toEqual({ token: 'secret' });
        details.flush({
          name: 'Bridge drawing',
          validUntil: '2026-12-28T12:30:00Z',
          mayDownload,
          fileName: mayDownload ? 'bridge.pdf' : null,
        });
        (await vi.waitFor(() => server.expectOne('/api/shared-document/pdf'))).flush(
          new Blob(['%PDF']),
        );
        await vi.waitFor(() => expect(page.querySelector('app-pdf-viewer')).toBeTruthy());

        // 12:30 UTC is 18:00 in India
        expect(page.textContent).toMatch(/Bridge drawing[^]*valid until 28 Dec 2026, 18:00/);
        expect(page.textContent.includes('Download')).toBe(mayDownload);
      },
    );
  }
});
