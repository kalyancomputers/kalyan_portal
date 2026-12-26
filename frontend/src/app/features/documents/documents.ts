import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { PopupBlocked } from '../../core/errors/popup-blocked';

export interface ProjectDocument {
  id: number;
  kind: 'ALLOTMENT_ORDER' | 'TS_ORDER';
  name: string;
  /** Only for a TS order. */
  orderNumber: string | null;
  fileName: string;
  sizeBytes: number;
  uploadedAt: string;
  /** Empty for a current document. The server sends replaced ones to the admin only. */
  replacedAt: string | null;
}

/** The PDFs of projects. The server checks for every call what the user may see. */
@Injectable({ providedIn: 'root' })
export class Documents {
  readonly #http = inject(HttpClient);

  findByProject(projectId: number | string): Promise<ProjectDocument[]> {
    return firstValueFrom(
      this.#http.get<ProjectDocument[]>(`/api/projects/${projectId}/documents`),
    );
  }

  /** The PDF that was there before is kept as replaced. */
  async addAllotmentOrder(projectId: number | string, name: string, file: File): Promise<void> {
    await this.#upload(`/api/projects/${projectId}/allotment-order`, { name, file });
  }

  /** Submits the stage "TS order uploaded" together with its PDF. */
  async submitTsOrder(
    projectId: number | string,
    number: string,
    date: string,
    file: File,
  ): Promise<void> {
    await this.#upload(`/api/projects/${projectId}/ts-order`, { number, date, file });
  }

  /** Opens the PDF in a new tab. Call it directly from a click, or the browser blocks the tab. */
  async open(document: ProjectDocument): Promise<void> {
    const tab = window.open('', '_blank');
    if (!tab) {
      throw new PopupBlocked();
    }
    tab.opener = null;
    tab.document.title = document.fileName;
    tab.document.body.textContent = 'Loading the PDF...';
    try {
      const pdf = await firstValueFrom(
        this.#http.get(`/api/documents/${document.id}/pdf`, { responseType: 'blob' }),
      );
      // The type is set here, so that the browser never treats the content as a web page.
      // The address stays valid until this page is reloaded: the tab needs it for "Save".
      tab.location.replace(
        URL.createObjectURL(new File([pdf], document.fileName, { type: 'application/pdf' })),
      );
    } catch (error) {
      tab.close();
      throw await withReadableBody(error);
    }
  }

  async #upload(url: string, fields: Record<string, string | File>): Promise<void> {
    const form = new FormData();
    Object.entries(fields).forEach(([name, value]) => form.append(name, value));
    await firstValueFrom(this.#http.post(url, form));
  }
}

/** For a PDF request, Angular also delivers the server's error message as a file. */
async function withReadableBody(error: unknown): Promise<unknown> {
  if (!(error instanceof HttpErrorResponse) || !(error.error instanceof Blob)) {
    return error;
  }
  let body: unknown = null;
  try {
    body = JSON.parse(await error.error.text());
  } catch {
    // Not from the portal server
  }
  return new HttpErrorResponse({
    error: body,
    status: error.status,
    statusText: error.statusText,
    url: error.url ?? undefined,
  });
}
