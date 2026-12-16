import { afterNextRender, Component, ElementRef, input, output, viewChild } from '@angular/core';
import { LucideCircleAlert, LucideX } from '@lucide/angular';

@Component({
  selector: 'aq-brand',
  template: '<img src="mark.svg" alt="" width="32" height="30">Аквариум',
  styles: [
    `
      :host {
        display: inline-flex;
        align-items: center;
        gap: 10px;
        font-size: 21px;
        font-weight: 710;
        letter-spacing: -0.055em;
        color: var(--text);
      }
    `,
  ],
})
export class Brand {}

@Component({
  selector: 'aq-avatar',
  template: '{{name().slice(0,1).toUpperCase()}}',
  styles: [
    `
      :host {
        display: inline-grid;
        place-items: center;
        flex: none;
        width: var(--avatar, 34px);
        aspect-ratio: 1;
        border-radius: 50%;
        background: linear-gradient(145deg, #404147, #202125);
        border: 1px solid #ffffff20;
        font-size: 14px;
        font-weight: 620;
        color: var(--text);
      }
    `,
  ],
})
export class Avatar {
  name = input.required<string>();
}

@Component({
  selector: 'aq-alert',
  imports: [LucideCircleAlert],
  template: '<svg lucideCircleAlert></svg><span role="alert"><ng-content /></span>',
  styles: [
    `
      :host {
        display: flex;
        align-items: center;
        gap: 9px;
        color: var(--danger);
        font-size: 14px;
      }
      svg {
        width: 18px;
      }
    `,
  ],
})
export class Alert {}

@Component({
  selector: 'aq-dialog',
  imports: [LucideX],
  template: ` <dialog
    #panel
    aria-labelledby="modal-heading"
    (cancel)="$event.preventDefault(); dismiss()"
    (click)="outside($event)"
  >
    <header>
      <h2 id="modal-heading">{{ heading() }}</h2>
      <button class="icon" aria-label="Закрыть" [disabled]="locked()" (click)="dismiss()">
        <svg lucideX></svg>
      </button>
    </header>
    <ng-content />
  </dialog>`,
  styles: [
    `
      dialog {
        padding: 0;
        width: min(440px, calc(100vw - 28px));
        max-width: none;
        max-height: 92dvh;
        background: var(--surface);
        color: var(--text);
        border: 1px solid var(--line);
        border-radius: 20px;
        box-shadow: 0 24px 100px #0007;
        overscroll-behavior: contain;
      }
      dialog[open] {
        animation: enter 0.18s ease-out;
      }
      dialog::backdrop {
        background: #000b;
        backdrop-filter: blur(6px);
      }
      header {
        display: flex;
        align-items: center;
        justify-content: space-between;
        padding: 10px 12px 10px 22px;
        border-bottom: 1px solid var(--line);
      }
      :host(.wide) dialog {
        width: min(870px, calc(100vw - 32px));
      }
      @media (max-width: 720px) {
        dialog {
          margin: auto 0 0;
          width: 100%;
          border-radius: 22px 22px 0 0;
          padding-bottom: env(safe-area-inset-bottom);
        }
        :host(.wide) dialog {
          width: 100%;
          height: 100dvh;
          max-height: 100dvh;
          border-radius: 0;
          border: 0;
          padding-top: env(safe-area-inset-top);
        }
        header {
          position: sticky;
          top: 0;
          background: var(--surface);
          z-index: 2;
        }
      }
    `,
  ],
})
export class Dialog {
  heading = input.required<string>();
  locked = input(false);
  closed = output<void>();
  panel = viewChild.required<ElementRef<HTMLDialogElement>>('panel');
  constructor() {
    afterNextRender(() => this.panel().nativeElement.showModal());
  }
  ngOnDestroy() {
    this.panel().nativeElement.close();
  }
  dismiss() {
    if (!this.locked()) this.closed.emit();
  }
  outside(e: MouseEvent) {
    const el = this.panel().nativeElement;
    if (e.target !== el) return;
    const box = el.getBoundingClientRect();
    if (e.clientX < box.left || e.clientX > box.right || e.clientY < box.top || e.clientY > box.bottom)
      this.dismiss();
  }
}
