import { Component, input, output, signal } from '@angular/core';
import {
  LucideHouse,
  LucidePlus,
  LucideRefreshCw,
  LucideLogOut,
  LucideChevronDown,
} from '@lucide/angular';
import { Avatar, Brand, Dialog } from './ui';

@Component({
  selector: 'aq-navigation',
  imports: [
    Avatar,
    Brand,
    Dialog,
    LucideHouse,
    LucidePlus,
    LucideRefreshCw,
    LucideLogOut,
    LucideChevronDown,
  ],
  template: ` <header>
      <button class="wordmark" aria-label="Аквариум, обновить ленту" (click)="refresh.emit()">
        <aq-brand />
      </button>
      <div class="tabs" role="group" aria-label="Какую ленту показать">
        @for (tab of tabs; track tab.id) {
          <button [attr.aria-pressed]="source() === tab.id" [disabled]="busy()" (click)="show.emit(tab.id)">
            {{ tab.name }}
          </button>
        }
        <button class="reload" title="Обновить ленту" aria-label="Обновить ленту" (click)="refresh.emit()" [disabled]="busy()">
          <svg lucideRefreshCw></svg>
        </button>
      </div>
      <nav aria-label="Основная навигация">
        <button class="icon home" aria-current="page" aria-label="Лента" (click)="refresh.emit()">
          <svg lucideHouse></svg>
        </button>
        <button
          class="primary create"
          [disabled]="busy()"
          aria-label="Добавить фото"
          (click)="compose.emit()"
        >
          <svg lucidePlus></svg><span>Создать</span>
        </button>
        <button aria-label="Аккаунт" class="account" (click)="menu.set(true)">
          <aq-avatar [name]="user()" /><svg lucideChevronDown></svg>
        </button>
      </nav>
    </header>
    @if (menu()) {
      <aq-dialog heading="Аккаунт" (closed)="menu.set(false)">
        <div class="identity"><aq-avatar [name]="user()" />{{ user() }}</div>
        <button class="exit" [disabled]="busy()" (click)="menu.set(false); logout.emit()">
          <svg lucideLogOut></svg>Выйти
        </button>
      </aq-dialog>
    }`,
  styles: [
    `
      header,
      nav,
      .identity {
        display: flex;
        align-items: center;
      }
      header,
      nav {
        justify-content: space-between;
        background: var(--bg);
      }
      header {
        padding: env(safe-area-inset-top) 12px 0 18px;
        height: var(--head);
        border-bottom: 1px solid var(--line);
      }
      nav {
        position: fixed;
        inset: auto 0 0;
        height: var(--foot);
        padding: 0 12% env(safe-area-inset-bottom);
        border-top: 1px solid var(--line);
        z-index: 2;
      }
      .account,
      .reload {
        min-width: 44px;
        min-height: 44px;
      }
      .tabs {
        display: flex;
        align-items: center;
        gap: 14px;
        font-size: 14px;
      }
      .tabs button {
        min-height: 44px;
        color: var(--muted);
      }
      .tabs button[aria-pressed='true'] {
        color: var(--text);
        font-weight: 640;
      }
      .account svg,
      .create span {
        display: none;
      }
      .account {
        --avatar: 29px;
      }
      .create {
        height: 38px;
        min-height: 38px;
        padding: 0 15px;
      }
      .create svg,
      .home svg {
        width: 24px;
        height: 24px;
      }
      .identity,
      .exit {
        padding: 18px 22px;
        gap: 12px;
        overflow-wrap: anywhere;
        font-weight: 600;
      }
      .exit {
        border-top: 1px solid var(--line);
        width: 100%;
        justify-content: start;
        color: var(--danger);
      }
      @media (max-width: 759px) and (max-height: 500px) {
        header {
          padding: 0 max(12px, env(safe-area-inset-right)) 0 max(12px, env(safe-area-inset-left));
        }
        nav {
          position: static;
          height: auto;
          padding: 0;
          border: 0;
          gap: 12px;
        }
        .home,
        .reload {
          display: none;
        }
      }
      @media (min-width: 760px) {
        header {
          padding: 0 clamp(22px, 3vw, 60px);
          display: grid;
          grid-template-columns: 1fr auto 1fr;
        }
        nav {
          position: static;
          height: auto;
          padding: 0;
          border: 0;
          gap: 22px;
          justify-self: end;
        }
        .wordmark {
          justify-self: start;
        }
        .create span,
        .account svg {
          display: block;
        }
        .tabs {
          gap: 22px;
          font-size: 15px;
        }
        .reload svg,
        .account svg {
          width: 16px;
          color: var(--muted);
        }
        .account {
          --avatar: 34px;
        }
        .create svg {
          width: 18px;
        }
        .home {
          display: none;
        }
      }
    `,
  ],
})
export class Navigation {
  user = input.required<string>();
  busy = input.required<boolean>();
  source = input.required<'following' | 'all'>();
  show = output<'following' | 'all'>();
  tabs = [
    { id: 'following', name: 'Подписки' },
    { id: 'all', name: 'Все' },
  ] as const;
  menu = signal(false);
  compose = output<void>();
  logout = output<void>();
  refresh = output<void>();
}
