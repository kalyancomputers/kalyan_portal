import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { withReadableBody } from '../documents/documents';

export interface DocumentLink {
  id: number;
  documentId: number;
  /** Who the link is for. */
  note: string;
  validUntil: string;
  mayDownload: boolean;
  timesOpened: number;
  lastOpenedAt: string | null;
  createdAt: string;
  revokedAt: string | null;
}

export interface NewLink {
  documentId: number;
  note: string;
  /** Indian time, as yyyy-mm-ddThh:mm. */
  validUntil: string;
  mayDownload: boolean;
}

/** What someone with a link gets to know. */
export interface SharedDocument {
  name: string;
  validUntil: string;
  mayDownload: boolean;
  /** Empty when the PDF is for viewing only. */
  fileName: string | null;
}

/** For the date pipe: all times of links are shown in Indian time. */
export const LINK_TIME = 'dd MMM yyyy, HH:mm';
export const INDIA = '+0530';

/** Temporary links to documents. The server checks a link again at every opening. */
@Injectable({ providedIn: 'root' })
export class Links {
  readonly #http = inject(HttpClient);

  /** The newest first. */
  findAll(): Promise<DocumentLink[]> {
    return firstValueFrom(this.#http.get<DocumentLink[]>('/api/document-links'));
  }

  /**
   * Returns the full link, which cannot be read again later.
   * Browsers never send the part after # to a server, so the secret stays out of all request logs.
   */
  async create(link: NewLink): Promise<string> {
    const { token } = await firstValueFrom(
      this.#http.post<{ token: string }>('/api/document-links', link),
    );
    return `${new URL('shared', document.baseURI).href}#${token}`;
  }

  async revoke(id: number): Promise<void> {
    await firstValueFrom(this.#http.post(`/api/document-links/${id}/revoke`, null));
  }

  open(token: string): Promise<SharedDocument> {
    return firstValueFrom(this.#http.post<SharedDocument>('/api/shared-document', { token }));
  }

  async readPdf(token: string): Promise<Uint8Array> {
    try {
      const pdf = await firstValueFrom(
        this.#http.post('/api/shared-document/pdf', { token }, { responseType: 'blob' }),
      );
      return new Uint8Array(await pdf.arrayBuffer());
    } catch (error) {
      throw await withReadableBody(error);
    }
  }
}
