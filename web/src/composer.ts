import { Component, input, output, signal } from '@angular/core';
import {
  LucideImagePlus,
  LucideReplace,
  LucideCheck,
  LucideChevronDown,
  LucideLink2,
} from '@lucide/angular';
import { Avatar, Dialog, Alert } from './ui';

@Component({
  selector: 'aq-composer',
  imports: [
    Avatar,
    Dialog,
    Alert,
    LucideImagePlus,
    LucideReplace,
    LucideCheck,
    LucideChevronDown,
    LucideLink2,
  ],
  template: ` <aq-dialog
    class="wide"
    heading="Новая публикация"
    [locked]="busy()"
    (closed)="cancel.emit()"
  >
    <form (submit)="submitted.emit($event)">
      <label class="picker" [class.filled]="preview()">
        @if (preview()) {
          <img [src]="preview()" alt="Предпросмотр фото" />
          <span class="replace"><svg lucideReplace></svg>Заменить</span>
        } @else {
          <svg lucideImagePlus></svg>
          <strong>Выбрать фото</strong>
          <small>JPEG или PNG до 12 МБ</small>
        }
        <input
          type="file"
          aria-label="Выбрать фото"
          name="file"
          accept="image/jpeg,image/png"
          required
          #photo
          [disabled]="busy()"
          (change)="choose.emit(photo.files?.[0])"
        />
      </label>
      <div class="editor">
        <div class="identity"><aq-avatar [name]="user()" />{{ user() }}</div>
        <textarea
          aria-label="Подпись"
          placeholder="Добавьте подпись…"
          name="caption"
          rows="3"
          maxlength="280"
          required
          #caption
          (input)="text.set(caption.value)"
        ></textarea>
        <small class="counter">{{ text().length }} / 280</small>
        <fieldset>
          <legend>Темы <small>Выберите одну или две</small></legend>
          <div class="tags">
            @for (topic of topics(); track topic) {
              <button
                class="tag"
                type="button"
                [attr.aria-pressed]="selected().includes(topic)"
                [disabled]="selected().length === 2 && !selected().includes(topic)"
                (click)="toggle.emit(topic)"
              >
                @if (selected().includes(topic)) {
                  <svg lucideCheck></svg>
                }
                {{ topic }}
              </button>
            }
          </div>
        </fieldset>
        <details>
          <summary><svg lucideLink2></svg>Источник и лицензия<svg lucideChevronDown></svg></summary>
          <label>Источник<input name="source" maxlength="500" /></label>
          <label>Лицензия<input name="license" maxlength="120" /></label>
        </details>
        @if (error()) {
          <aq-alert>{{ error() }}</aq-alert>
        }
        <button
          class="primary"
          [disabled]="busy() || !preview() || !selected().length || !text().trim()"
        >
          {{ busy() ? 'Публикуем…' : 'Опубликовать' }}
        </button>
      </div>
    </form>
  </aq-dialog>`,
  styles: [
    `
      form {
        padding: 18px;
      }
      .picker {
        position: relative;
        display: flex;
        flex-direction: column;
        justify-content: center;
        align-items: center;
        gap: 6px;
        min-height: clamp(154px, 25dvh, 270px);
        background: #101012;
        border: 1px dashed #424248;
        border-radius: 14px;
        overflow: hidden;
      }
      .picker > svg {
        width: 34px;
        height: 34px;
        margin-bottom: 8px;
        color: var(--muted);
      }
      .picker strong {
        font-size: 15px;
      }
      .picker input,
      .picker img {
        position: absolute;
        inset: 0;
        width: 100%;
        height: 100%;
        margin: 0;
        object-fit: contain;
      }
      .picker input {
        opacity: 0;
        cursor: pointer;
      }
      .picker:focus-within {
        outline: 2px solid var(--focus);
      }
      .picker.filled {
        background: #050505;
        border: 0;
        min-height: 32dvh;
      }
      .replace {
        position: absolute;
        bottom: 12px;
        right: 12px;
        display: flex;
        gap: 8px;
        align-items: center;
        background: #101012db;
        border-radius: 9px;
        padding: 8px 12px;
        color: white;
      }
      .editor {
        display: flex;
        flex-direction: column;
        gap: 16px;
        padding-top: 20px;
      }
      .identity,
      summary,
      .tags {
        display: flex;
        align-items: center;
        gap: 9px;
      }
      .identity {
        font-weight: 620;
        overflow-wrap: anywhere;
        --avatar: 30px;
      }
      textarea {
        border: 0;
        background: transparent;
        padding: 0;
        resize: none;
        line-height: 1.55;
        border-radius: 4px;
      }
      .counter {
        align-self: end;
        margin-top: -12px;
        font-variant-numeric: tabular-nums;
      }
      fieldset,
      details {
        margin: 0;
        padding: 16px 0 0;
        border: 0;
        border-top: 1px solid var(--line);
        min-width: 0;
      }
      legend {
        float: left;
        width: 100%;
        margin-bottom: 12px;
        padding: 0;
        font-weight: 600;
      }
      legend small {
        margin-left: 8px;
      }
      .tags {
        clear: both;
        flex-wrap: wrap;
        gap: 7px;
      }
      .tag {
        font-size: 13px;
        border: 1px solid var(--line);
        border-radius: 24px;
        padding: 8px 13px;
        background: var(--field);
        gap: 4px;
      }
      .tag[aria-pressed='true'] {
        background: var(--text);
        color: var(--bg);
      }
      .tag:disabled {
        opacity: 0.57;
      }
      .tag svg {
        width: 15px;
        height: 15px;
      }
      summary {
        list-style: none;
        cursor: pointer;
        font-size: 14px;
        font-weight: 550;
      }
      summary::-webkit-details-marker {
        display: none;
      }
      summary svg:last-child {
        margin-left: auto;
        color: var(--muted);
      }
      details[open] summary svg:last-child {
        transform: rotate(180deg);
      }
      details label {
        display: block;
        margin-top: 12px;
      }
      details input {
        margin-top: 5px;
      }
      .primary {
        margin-top: auto;
        min-height: 46px;
      }
      @media (min-width: 721px) {
        form {
          display: grid;
          grid-template-columns: 1.12fr 1fr;
          padding: 0;
        }
        .picker,
        .picker.filled {
          border-radius: 0;
          border: 0;
          min-height: 460px;
        }
        .editor {
          padding: 24px;
          border-left: 1px solid var(--line);
          min-width: 0;
          gap: 20px;
        }
      }
    `,
  ],
})
export class Composer {
  user = input.required<string>();
  busy = input.required<boolean>();
  error = input.required<string>();
  preview = input.required<string>();
  selected = input.required<string[]>();
  topics = input.required<string[]>();
  text = signal('');
  choose = output<File | undefined>();
  toggle = output<string>();
  submitted = output<SubmitEvent>();
  cancel = output<void>();
}
