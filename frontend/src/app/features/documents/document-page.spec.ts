import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { DocumentPage } from './document-page';

describe('document page', () => {
  it('shows the PDF without right click, save and print', async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ id: '1', documentId: '7' }) } },
        },
      ],
    });
    const fixture = TestBed.createComponent(DocumentPage);
    const server = TestBed.inject(HttpTestingController);
    const page = fixture.nativeElement as HTMLElement;
    const refuses = (event: Event) => !document.dispatchEvent(event);
    const key = (name: string) =>
      new KeyboardEvent('keydown', { key: name, ctrlKey: true, cancelable: true });

    server.expectOne('/api/projects/1').flush({ code: 'KC-2026-001', name: 'Anklav road' });
    server
      .expectOne('/api/projects/1/documents')
      .flush([{ id: 7, name: 'TS order', orderNumber: 'TS/1', fileName: 'order.pdf' }]);
    (await vi.waitFor(() => server.expectOne('/api/documents/7/pdf'))).flush(new Blob(['%PDF']));
    await vi.waitFor(() => expect(page.querySelector('app-pdf-viewer')).toBeTruthy());

    expect(page.textContent).toMatch(/TS order TS\/1[^]*order.pdf · KC-2026-001[^]*Back/);
    expect(refuses(new MouseEvent('contextmenu', { cancelable: true }))).toBe(true);
    expect(refuses(key('s')) && refuses(key('p'))).toBe(true);
    expect(refuses(key('c'))).toBe(false);

    fixture.destroy();
    expect(refuses(new MouseEvent('contextmenu', { cancelable: true }))).toBe(false);
  });
});
