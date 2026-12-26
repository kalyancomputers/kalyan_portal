import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { DocumentPage } from './document-page';

describe('document page', () => {
  it('shows and downloads the PDF, without right click, save and print keys', async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ id: '7' }) } },
        },
      ],
    });
    const fixture = TestBed.createComponent(DocumentPage);
    const server = TestBed.inject(HttpTestingController);
    const page = fixture.nativeElement as HTMLElement;
    const refuses = (event: Event) => !document.dispatchEvent(event);
    const key = (name: string) =>
      new KeyboardEvent('keydown', { key: name, ctrlKey: true, cancelable: true });

    server.expectOne('/api/documents/7').flush({
      document: { id: 7, name: 'TS order', orderNumber: 'TS/1', fileName: 'order' },
      project: { code: 'KC-2026-001', name: 'Anklav road' },
    });
    (await vi.waitFor(() => server.expectOne('/api/documents/7/pdf'))).flush(new Blob(['%PDF']));
    await vi.waitFor(() => expect(page.querySelector('app-pdf-viewer')).toBeTruthy());

    expect(page.textContent).toMatch(/TS order TS\/1[^]*order · KC-2026-001[^]*Download[^]*Back/);
    expect(refuses(new MouseEvent('contextmenu', { cancelable: true }))).toBe(true);
    expect(refuses(key('s')) && refuses(key('p'))).toBe(true);
    expect(refuses(key('c'))).toBe(false);

    let saved: { name: string; file: Blob } | undefined;
    const create = vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:pdf');
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      saved = { name: this.download, file: create.mock.lastCall![0] as Blob };
    });
    [...page.querySelectorAll('button')]
      .find((button) => button.textContent.includes('Download'))!
      .click();
    expect(saved?.name).toBe('order.pdf');
    expect(await saved?.file.text()).toBe('%PDF');
    click.mockRestore();
    create.mockRestore();

    fixture.destroy();
    expect(refuses(new MouseEvent('contextmenu', { cancelable: true }))).toBe(false);
  });
});
