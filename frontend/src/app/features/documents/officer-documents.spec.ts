import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { OfficerDocuments } from './officer-documents';

describe('officer documents', () => {
  it('offers nothing but viewing', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const fixture = TestBed.createComponent(OfficerDocuments);
    const server = TestBed.inject(HttpTestingController);
    const page = fixture.nativeElement as HTMLElement;
    (await vi.waitFor(() => server.expectOne('/api/my-areas'))).flush([
      { level: 'DIVISION', id: 1, label: 'Anand division' },
    ]);
    server.expectOne('/api/documents').flush([
      {
        document: { id: 7, kind: 'ALLOTMENT_ORDER', name: 'Allotment order', fileName: 'a.pdf' },
        project: {
          id: 1,
          code: 'KC-2026-001',
          name: 'Anklav road',
          division: 'Anand',
          taluka: 'Anklav',
          status: 'STARTED',
        },
      },
    ]);
    await vi.waitFor(() => expect(page.textContent).toContain('KC-2026-001 · Anklav road'));
    expect(page.textContent).toMatch(/View only[^]*Anand division[^]*Anand \/ Anklav[^]*Started/);
    const actions = [...page.querySelectorAll('a, button')].map((e) => e.textContent.trim());
    expect(actions).toEqual(['View']);
    expect(page.querySelector('a')?.getAttribute('href')).toBe('/documents/7');
  });
});
