import {
  Component,
  DestroyRef,
  ElementRef,
  ErrorHandler,
  afterNextRender,
  inject,
  input,
  signal,
  viewChild,
  viewChildren,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import type { PDFDocumentLoadingTask, PDFDocumentProxy, RenderTask } from 'pdfjs-dist';

const ZOOMS = [0.5, 0.75, 1, 1.25, 1.5, 2, 3];
/** Phones refuse larger pictures. */
const MAX_PIXELS = 16_000_000;

interface Page {
  number: number;
  width: number;
  height: number;
}

/**
 * Shows a PDF for viewing only: <app-pdf-viewer [content]="bytes" />
 * The pages are drawn as pictures, so there is no download or print button and no text to copy. While it is open,
 * right click, Ctrl+S and Ctrl+P do nothing, and a printed page is empty (styles.scss).
 * This keeps normal users from copying. It cannot stop screenshots or experts: the server decides who gets a PDF.
 */
@Component({
  selector: 'app-pdf-viewer',
  imports: [MatButtonModule],
  host: {
    '(document:contextmenu)': '$event.preventDefault()',
    '(document:keydown)': 'blockSaveAndPrint($event)',
    '(dragstart)': '$event.preventDefault()',
  },
  template: `
    @if (problem()) {
      <p class="form-error" role="alert">{{ problem() }}</p>
    } @else {
      <div class="bar">
        <span class="muted">
          @if (pages().length > 0) {
            {{ pages().length }} {{ pages().length === 1 ? 'page' : 'pages' }} · View only
          } @else {
            Loading the PDF...
          }
        </span>
        <button
          matButton="outlined"
          aria-label="Zoom out"
          [disabled]="zoom() === 0"
          (click)="changeZoom(-1)"
        >
          −
        </button>
        <span class="zoom" aria-live="polite">{{ zooms[zoom()] * 100 }}%</span>
        <button
          matButton="outlined"
          aria-label="Zoom in"
          [disabled]="zoom() === zooms.length - 1"
          (click)="changeZoom(1)"
        >
          +
        </button>
      </div>
      <div #box class="box" tabindex="0" role="region" aria-label="Pages of the PDF">
        @for (page of pages(); track page.number) {
          <div
            #holder
            class="page"
            role="img"
            [attr.aria-label]="'Page ' + page.number"
            [attr.data-page]="page.number"
            [style.width]="'calc(min(100%, 60rem) * ' + zooms[zoom()] + ')'"
            [style.aspect-ratio]="page.width + ' / ' + page.height"
          ></div>
        }
      </div>
    }
  `,
  styles: `
    :host {
      display: block;
      user-select: none;
      -webkit-touch-callout: none;
    }
    .bar {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      margin-bottom: 0.75rem;
    }
    .bar .muted {
      flex: 1;
    }
    .bar button {
      min-width: 2.75rem;
      padding: 0;
    }
    .zoom {
      min-width: 3rem;
      text-align: center;
    }
    .box {
      height: calc(100dvh - 16rem);
      min-height: 20rem;
      padding: 1rem;
      overflow: auto;
      box-sizing: border-box;
      border-radius: 6px;
      background: #edf0f8;
    }
    .page {
      margin: 0 auto 1rem;
      background: #ffffff;
      box-shadow: 0 1px 4px rgb(11 31 58 / 25%);
    }
    @media (max-width: 48rem) {
      .box {
        padding: 0.5rem;
      }
    }
  `,
})
export class PdfViewer {
  readonly content = input.required<Uint8Array>();

  protected readonly zooms = ZOOMS;
  protected readonly zoom = signal(ZOOMS.indexOf(1));
  protected readonly pages = signal<Page[]>([]);
  protected readonly problem = signal('');

  protected readonly box = viewChild<ElementRef<HTMLElement>>('box');
  protected readonly holders = viewChildren<ElementRef<HTMLElement>>('holder');

  readonly #errors = inject(ErrorHandler);
  readonly #drawing = new Map<HTMLElement, RenderTask>();
  /** Only pages on or near the screen are drawn. The others would use too much memory. */
  readonly #near = new Set<HTMLElement>();
  #loading?: PDFDocumentLoadingTask;
  #pdf?: PDFDocumentProxy;
  #closed = false;
  #stopWatching = (): void => undefined;

  constructor() {
    afterNextRender(() => void this.#open());
    inject(DestroyRef).onDestroy(() => {
      this.#closed = true;
      this.#stopWatching();
      this.#drawing.forEach((task) => task.cancel());
      void this.#loading?.destroy();
    });
  }

  protected blockSaveAndPrint(event: KeyboardEvent): void {
    if ((event.ctrlKey || event.metaKey) && ['s', 'p'].includes(event.key.toLowerCase())) {
      event.preventDefault();
    }
  }

  /** The new size of the pages makes #watch draw them again. */
  protected changeZoom(step: number): void {
    this.zoom.update((zoom) => zoom + step);
  }

  async #open(): Promise<void> {
    try {
      // Loaded only here, because it is large
      const pdfjs = await import('pdfjs-dist');
      const files = new URL('pdfjs/', document.baseURI).href;
      // The version keeps the browser from using an old copy after an update
      pdfjs.GlobalWorkerOptions.workerSrc = `${files}pdf.worker.min.mjs?v=${pdfjs.version}`;
      if (this.#closed) {
        return;
      }
      this.#loading = pdfjs.getDocument({
        // A copy, because PDF.js takes the bytes away
        data: this.content().slice(),
        cMapUrl: `${files}cmaps/`,
        iccUrl: `${files}iccs/`,
        standardFontDataUrl: `${files}standard_fonts/`,
        wasmUrl: `${files}wasm/`,
      });
      const pdf = await this.#loading.promise;
      const pages = await Promise.all(
        Array.from({ length: pdf.numPages }, async (_, index) => {
          const { width, height } = (await pdf.getPage(index + 1)).getViewport({ scale: 1 });
          return { number: index + 1, width, height };
        }),
      );
      if (this.#closed) {
        return;
      }
      this.#pdf = pdf;
      this.pages.set(pages);
      // The page elements exist only after the next rendering
      setTimeout(() => this.#watch());
    } catch (error) {
      if (!this.#closed) {
        this.problem.set(this.#describe(error));
      }
    }
  }

  #describe(error: unknown): string {
    switch ((error as Error | undefined)?.name) {
      case 'PasswordException':
        return 'This PDF is protected with a password and cannot be shown here.';
      case 'InvalidPDFException':
        return 'This PDF is damaged and cannot be shown.';
      default:
        this.#errors.handleError(error);
        return 'The PDF cannot be shown. Reload the page and try again.';
    }
  }

  #watch(): void {
    if (this.#closed) {
      return;
    }
    const near = new IntersectionObserver(
      (entries) => {
        for (const { target, isIntersecting } of entries) {
          const holder = target as HTMLElement;
          if (isIntersecting) {
            this.#near.add(holder);
            void this.#draw(holder);
          } else {
            this.#near.delete(holder);
            this.#drawing.get(holder)?.cancel();
            holder.replaceChildren();
          }
        }
      },
      { root: this.box()?.nativeElement, rootMargin: '50%' },
    );
    let wait: ReturnType<typeof setTimeout> | undefined;
    // After zooming, turning a phone or resizing the window
    const resized = new ResizeObserver(() => {
      clearTimeout(wait);
      wait = setTimeout(() => this.#near.forEach((holder) => void this.#draw(holder)), 150);
    });
    this.holders().forEach(({ nativeElement }) => near.observe(nativeElement));
    resized.observe(this.holders()[0].nativeElement);
    this.#stopWatching = () => {
      clearTimeout(wait);
      near.disconnect();
      resized.disconnect();
    };
  }

  /** Draws the page in the size it has on the screen. The old picture stays until the new one is ready. */
  async #draw(holder: HTMLElement): Promise<void> {
    let task: RenderTask | undefined;
    try {
      const page = await this.#pdf!.getPage(Number(holder.dataset['page']));
      if (this.#closed || !this.#near.has(holder)) {
        return;
      }
      const original = page.getViewport({ scale: 1 });
      const scale = Math.min(
        (holder.clientWidth * window.devicePixelRatio) / original.width,
        Math.sqrt(MAX_PIXELS / (original.width * original.height)),
      );
      const viewport = page.getViewport({ scale });
      const canvas = document.createElement('canvas');
      canvas.width = Math.floor(viewport.width);
      canvas.height = Math.floor(viewport.height);
      canvas.style.cssText = 'display: block; width: 100%; height: 100%';
      if (Number((holder.firstChild as HTMLCanvasElement | null)?.width) === canvas.width) {
        return;
      }
      this.#drawing.get(holder)?.cancel();
      task = page.render({ canvas, viewport });
      this.#drawing.set(holder, task);
      await task.promise;
      if (this.#drawing.get(holder) === task) {
        holder.replaceChildren(canvas);
      }
    } catch (error) {
      if ((error as Error).name !== 'RenderingCancelledException' && !this.#closed) {
        holder.textContent = 'This page cannot be shown.';
        this.#errors.handleError(error);
      }
    } finally {
      if (task && this.#drawing.get(holder) === task) {
        this.#drawing.delete(holder);
      }
    }
  }
}
