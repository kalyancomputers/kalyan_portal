import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ProjectStatus } from '../projects/project.models';

export type DocumentKind =
  'ALLOTMENT_ORDER' | 'TS_ORDER' | 'DTP_ORDER' | 'BILL' | 'DRAWING' | 'REPORT' | 'OTHER';

export const CATEGORY_NAMES: Record<DocumentKind, string> = {
  ALLOTMENT_ORDER: 'Work Orders',
  TS_ORDER: 'TS Orders',
  DTP_ORDER: 'DTP Orders',
  BILL: 'Bills',
  DRAWING: 'Drawings',
  REPORT: 'Reports',
  OTHER: 'Other',
};

/** Added on the Documents screen. The server shows them to the admin only. */
export const ADDED_KINDS: DocumentKind[] = ['BILL', 'DRAWING', 'REPORT', 'OTHER'];

/** Stages that are submitted together with a PDF. */
export type OrderKind = 'TS_ORDER' | 'DTP_ORDER';

export interface Order {
  number: string;
  date: string;
  /** Also the name of the file in Google Drive. */
  name: string;
  file: File;
}

export interface ProjectDocument {
  id: number;
  kind: DocumentKind;
  name: string;
  /** Only for TS and DTP orders. */
  orderNumber: string | null;
  fileName: string;
  sizeBytes: number;
  uploadedAt: string;
  /** Both are empty for a current document. The server sends the others to the admin only. */
  replacedAt: string | null;
  removedAt: string | null;
}

export interface DocumentWithProject {
  document: ProjectDocument;
  project: {
    id: number;
    code: string;
    name: string;
    division: string;
    subDivision: string;
    taluka: string;
    status: ProjectStatus;
    archived: boolean;
  };
}

export function isCurrent(document: ProjectDocument): boolean {
  return !document.replacedAt && !document.removedAt;
}

/** The PDFs of projects. The server checks for every call what the user may see. */
@Injectable({ providedIn: 'root' })
export class Documents {
  readonly #http = inject(HttpClient);

  /** The newest first. */
  findAll(): Promise<DocumentWithProject[]> {
    return firstValueFrom(this.#http.get<DocumentWithProject[]>('/api/documents'));
  }

  findOne(id: number | string): Promise<DocumentWithProject> {
    return firstValueFrom(this.#http.get<DocumentWithProject>(`/api/documents/${id}`));
  }

  async add(projectId: string, kind: DocumentKind, name: string, file: File): Promise<void> {
    await this.#upload('/api/documents', { projectId, kind, name, file });
  }

  /** The PDF is kept, but only the admin can still see it. */
  async remove(id: number): Promise<void> {
    await firstValueFrom(this.#http.delete(`/api/documents/${id}`));
  }

  findByProject(projectId: number | string): Promise<ProjectDocument[]> {
    return firstValueFrom(
      this.#http.get<ProjectDocument[]>(`/api/projects/${projectId}/documents`),
    );
  }

  /** The PDF that was there before is kept as replaced. */
  async addAllotmentOrder(projectId: number | string, name: string, file: File): Promise<void> {
    await this.#upload(`/api/projects/${projectId}/allotment-order`, { name, file });
  }

  /** Submits the stage of this order together with its PDF. */
  async submitOrder(projectId: number | string, kind: OrderKind, order: Order): Promise<void> {
    const path = kind === 'TS_ORDER' ? 'ts-order' : 'dtp-order';
    await this.#upload(`/api/projects/${projectId}/${path}`, { ...order });
  }

  async readPdf(id: number): Promise<Uint8Array> {
    try {
      const pdf = await firstValueFrom(
        this.#http.get(`/api/documents/${id}/pdf`, { responseType: 'blob' }),
      );
      return new Uint8Array(await pdf.arrayBuffer());
    } catch (error) {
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
export async function withReadableBody(error: unknown): Promise<unknown> {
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
