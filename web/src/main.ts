import { Component, computed, HostListener, signal } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';

import { Login } from './login';
import { Navigation } from './navigation';
import { Composer } from './composer';
import { Avatar, Dialog, Alert } from './ui';
import {
  LucideChevronDown,
  LucideChevronUp,
  LucideEllipsis,
  LucideImages,
  LucidePlus,
  LucideRefreshCw,
  LucideTrash2,
  LucideUsersRound,
} from '@lucide/angular';

interface Session {
  username: string | null;
  csrf: string;
}
interface Post {
  id: number;
  author: string;
  caption: string;
  topics: string[];
  source: string;
  license: string;
  photo: string;
  thumbnail: string;
  createdAt: string;
}
export type Source = 'following' | 'all';
interface Page {
  items: { post: Post; reason: string }[];
  next: string | null;
  strategy: string;
  version: string;
}

@Component({
  selector: 'aq-root',
  imports: [
    Login,
    Navigation,
    Composer,
    Avatar,
    Dialog,
    Alert,
    LucideChevronDown,
    LucideChevronUp,
    LucideEllipsis,
    LucideImages,
    LucidePlus,
    LucideRefreshCw,
    LucideTrash2,
    LucideUsersRound,
  ],
  templateUrl: './app.html',
})
class Aquarium {
  user = signal<string | null>(null);
  busy = signal(false);
  error = signal('');
  composing = signal(false);
  preview = signal('');
  topics = signal<string[]>([]);
  selected = signal<string[]>([]);
  posts = signal<Post[]>([]);
  index = signal(0);
  current = computed(() => this.posts()[this.index()]);
  next = signal<string | null>(null);
  source = signal<Source>('all');
  follows = signal<string[]>([]);
  failedImage = signal(false);
  starting = signal(true);
  ratio = signal(1);
  deleting = signal(false);
  private csrf = '';
  private startY = 0;
  private wheelUntil = 0;
  private date = new Intl.DateTimeFormat('ru', {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  });

  constructor() {
    void this.refresh().finally(() => this.starting.set(false));
  }

  time(instant: string) {
    return this.date.format(new Date(instant));
  }

  private async request<T>(path: string, method = 'GET', body?: BodyInit): Promise<T> {
    const res = await fetch('/api/' + path, {
      method,
      body,
      headers: method === 'GET' ? {} : { 'X-CSRF-TOKEN': this.csrf },
    });
    if (res.status === 401 && path === 'login') throw new Error('Неверное имя или пароль');
    if (res.status === 401 || res.status === 403) {
      this.clear();
      throw new Error('Сессия истекла. Войдите снова.');
    }
    if (res.status === 429) {
      const s = Number(res.headers.get('Retry-After')) || 60;
      throw new Error(s < 60 ? `Много попыток. Подождите ${s} с.` : `Много попыток. Подождите ${Math.ceil(s / 60)} мин.`);
    }
    if (res.status === 413) throw new Error('Фото больше 12 МБ');
    if (res.status === 415) throw new Error('Нужен JPEG или PNG до 50 Мп и 16 000 пикселей по стороне.');
    if (res.status === 400) throw new Error('Проверьте подпись и темы.');
    if (!res.ok) throw new Error('Не удалось выполнить запрос. Попробуйте ещё раз.');
    return res.status === 204 ? (undefined as T) : ((await res.json()) as T);
  }

  private async run(action: () => Promise<void>) {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await action();
    } catch (e) {
      this.error.set(
        e instanceof TypeError
          ? 'Нет связи с сервером. Проверьте сеть.'
          : e instanceof Error
            ? e.message
            : 'Не удалось загрузить данные',
      );
    } finally {
      this.busy.set(false);
    }
  }

  private async session() {
    const session = await this.request<Session>('session');
    this.csrf = session.csrf;
    this.user.set(session.username);
  }

  refresh() {
    return this.run(async () => {
      await this.session();
      if (this.user()) await this.enter();
    });
  }

  login(event: SubmitEvent) {
    event.preventDefault();
    const data = new FormData(event.target as HTMLFormElement);
    void this.run(async () => {
      await this.session();
      await this.request(
        'login',
        'POST',
        new URLSearchParams({
          username: String(data.get('username')).trim(),
          password: String(data.get('password')),
        }),
      );

      await this.session();
      await this.enter();
    });
  }

  private async enter() {
    const first = !this.follows().length;
    this.follows.set(await this.request<string[]>('follows'));
    if (first && this.follows().length && !this.posts().length) this.source.set('following');
    await this.load();
  }

  show(source: Source) {
    void this.run(async () => {
      this.source.set(source);
      this.posts.set([]);
      this.next.set(null);
      await this.load();
    });
  }

  follow(author: string) {
    void this.run(async () => {
      const followed = this.follows().includes(author);
      await this.request('follows/' + encodeURIComponent(author), followed ? 'DELETE' : 'PUT');
      this.follows.update((list) => (followed ? list.filter((a) => a !== author) : [...list, author]));
    });
  }

  private clear() {
    this.user.set(null);
    this.follows.set([]);
    this.source.set('all');
    this.posts.set([]);
    this.next.set(null);
    this.move(0);
    this.close();
  }

  logout() {
    void this.run(async () => {
      await this.request('logout', 'POST');
      this.clear();
    });
  }

  private async load(cursor?: string) {
    const page = await this.request<Page>(
      'feed?source=' + this.source() + (cursor ? '&cursor=' + encodeURIComponent(cursor) : ''),
    );
    const posts = page.items.map((i) => i.post);
    this.posts.set(cursor ? this.posts().concat(posts) : posts);
    this.next.set(page.next);
    if (!cursor) this.move(0);
  }

  private move(to: number) {
    this.index.set(to);
    this.failedImage.set(false);
  }

  step(direction: number) {
    if (this.busy() || this.composing() || !this.current()) return;
    const target = this.index() + direction;
    if (target < 0) return;
    const cursor = this.next();
    if (target < this.posts().length) {
      this.error.set('');
      this.move(target);
    } else if (cursor) {
      void this.run(async () => {
        await this.load(cursor);
        if (target < this.posts().length) this.move(target);
      });
    }
  }

  @HostListener('window:keydown', ['$event'])
  key(e: KeyboardEvent) {
    if (document.querySelector('dialog[open]')) return;
    if (this.composing() || !this.current()) return;
    if (['ArrowDown', 'ArrowRight', 'ArrowUp', 'ArrowLeft'].includes(e.key)) {
      e.preventDefault();
      this.step(['ArrowDown', 'ArrowRight'].includes(e.key) ? 1 : -1);
    }
  }

  scrollCaption(e: WheelEvent) {
    const element = e.currentTarget as HTMLElement;
    if (element.scrollHeight > element.clientHeight) e.stopPropagation();
  }

  wheel(e: WheelEvent) {
    if (e.ctrlKey || Math.abs(e.deltaY) < 2) return;
    const now = performance.now();
    if (now > this.wheelUntil) this.step(Math.sign(e.deltaY));
    this.wheelUntil = now + 220;
  }

  touch(e: TouchEvent) {
    this.startY = e.touches[0].clientY;
  }
  swipe(e: TouchEvent) {
    const offset = this.startY - e.changedTouches[0].clientY;
    if (Math.abs(offset) > 45) this.step(Math.sign(offset));
  }

  compose() {
    void this.run(async () => {
      this.topics.set(await this.request<string[]>('topics'));
      this.composing.set(true);
    });
  }

  close() {
    URL.revokeObjectURL(this.preview());
    this.preview.set('');
    this.selected.set([]);
    this.error.set('');
    this.composing.set(false);
  }

  choose(file: File | undefined) {
    URL.revokeObjectURL(this.preview());
    this.error.set('');
    this.preview.set('');
    if (!file) return;
    if (file.size > 12 * 1024 * 1024) this.error.set('Фото больше 12 МБ');
    else this.preview.set(URL.createObjectURL(file));
  }

  toggle(topic: string) {
    this.selected.update((list) =>
      list.includes(topic) ? list.filter((t) => t !== topic) : [...list, topic],
    );
  }

  publish(e: SubmitEvent) {
    e.preventDefault();
    const data = new FormData(e.target as HTMLFormElement);
    this.selected().forEach((topic) => data.append('topics', topic));
    void this.run(async () => {
      const post = await this.request<Post>('posts', 'POST', data);
      this.close();
      this.source.set('all'); // свой пост виден во вкладке «Все»
      this.posts.set([post]);
      this.move(0);
      await this.load();
    });
  }

  remove(post: Post) {
    void this.run(async () => {
      await this.request('posts/' + post.id, 'DELETE');
      this.posts.update((list) => list.filter((p) => p.id !== post.id));
      this.move(Math.max(0, Math.min(this.index(), this.posts().length - 1)));
      if (!this.posts().length) await this.load();
    });
  }
}

bootstrapApplication(Aquarium).catch(console.error);
