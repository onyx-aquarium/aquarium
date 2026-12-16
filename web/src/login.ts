import { Component, input, output, signal } from '@angular/core';
import {
  LucideArrowRight,
  LucideEye,
  LucideEyeOff,
  LucideLockKeyhole,
  LucideUserRound,
} from '@lucide/angular';
import { Brand, Alert } from './ui';

@Component({
  selector: 'aq-login',
  imports: [Brand, Alert, LucideArrowRight, LucideEye, LucideEyeOff, LucideLockKeyhole, LucideUserRound],
  template: ` <main>
    <div class="cover"><aq-brand /></div>
    <form (submit)="submitted.emit($event)">
      <h1>С возвращением</h1>
      <p>Войдите в свой аккаунт</p>
      <label for="username">Имя пользователя</label>
      <div class="field">
        <svg lucideUserRound></svg>
        <input
          id="username"
          placeholder="Введите имя"
          name="username"
          autocomplete="username"
          autocapitalize="none"
          spellcheck="false"
          maxlength="32"
          required
        />
      </div>
      <label for="password">Пароль</label>
      <div class="field">
        <svg lucideLockKeyhole></svg>
        <input
          id="password"
          placeholder="Введите пароль"
          name="password"
          autocomplete="current-password"
          [type]="visible() ? 'text' : 'password'"
          required
        />
        <button
          type="button"
          class="icon"
          (click)="visible.set(!visible())"
          [attr.aria-label]="visible() ? 'Скрыть пароль' : 'Показать пароль'"
        >
          @if (visible()) {
            <svg lucideEyeOff></svg>
          } @else {
            <svg lucideEye></svg>
          }
        </button>
      </div>
      @if (error()) {
        <aq-alert>{{ error() }}</aq-alert>
      }
      <button class="primary" [disabled]="busy()">
        @if (busy()) {
          <span class="spinner"></span>Загрузка…
        } @else {
          Войти <svg lucideArrowRight></svg>
        }
      </button>
    </form>
  </main>`,
  styles: [
    `
      main {
        min-height: 100svh;
        display: flex;
        flex-direction: column;
      }
      .cover {
        height: clamp(210px, 42svh, 85vw);
        background:
          linear-gradient(180deg, #0009, transparent 30%, transparent 67%, var(--bg)),
          url(/cover.webp) 50% 45% / cover;
      }
      aq-brand {
        margin: calc(22px + env(safe-area-inset-top)) 24px;
      }
      form {
        width: min(calc(100% - 48px), 370px);
        margin: clamp(12px, 4svh, 46px) auto 40px;
        animation: enter 0.28s ease-out;
      }
      h1 {
        font-size: clamp(28px, 6.6vw, 34px);
        font-weight: 680;
        letter-spacing: -0.048em;
        line-height: 1.2;
      }
      p {
        margin: 9px 0 32px;
        color: var(--muted);
        font-size: 15px;
      }
      label {
        display: block;
        margin: 20px 0 8px;
      }
      .field {
        display: flex;
        align-items: center;
        background: var(--field);
        border: 1px solid var(--line);
        border-radius: var(--radius);
        height: 52px;
        color: var(--muted);
        padding: 0 4px 0 15px;
        transition: border-color 0.15s;
      }
      .field:focus-within {
        border-color: var(--focus);
      }
      .field input {
        background: none;
        border: 0;
        outline: none;
        padding: 0 11px;
        height: 100%;
      }
      .field svg {
        width: 19px;
      }
      aq-alert {
        margin-top: 16px;
      }
      .primary {
        width: 100%;
        height: 52px;
        margin-top: 28px;
        font-size: 15px;
      }
      @media (min-width: 820px) {
        main {
          display: grid;
          grid-template-columns: 52% 1fr;
          padding: 18px;
        }
        .cover {
          height: auto;
          min-height: calc(100svh - 36px);
          border-radius: 22px;
          background-image: linear-gradient(145deg, #0007, transparent 42%), url(/cover.webp);
        }
        aq-brand {
          margin: 34px 38px;
          font-size: 24px;
        }
        form {
          margin: auto;
          width: min(78%, 372px);
        }
      }
      @media (max-height: 500px) and (max-width: 819px) {
        .cover {
          background: none;
          height: 70px;
        }
      }
    `,
  ],
})
export class Login {
  busy = input.required<boolean>();
  error = input.required<string>();
  submitted = output<SubmitEvent>();
  visible = signal(false);
}
