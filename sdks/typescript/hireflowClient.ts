/**
 * HireFlow Official TypeScript/JavaScript SDK Foundation (v2.0.0-alpha)
 * Not published to npm without explicit release authorization.
 */
import crypto from 'node:crypto';

export interface HireFlowClientOptions {
  baseUrl: string;
  apiKey?: string;
  accessToken?: string;
  timeoutMs?: number;
}

export class HireFlowApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly errorCode: string,
    message: string,
    public readonly correlationId?: string
  ) {
    super(message);
    this.name = 'HireFlowApiError';
  }
}

export class HireFlowClient {
  private readonly baseUrl: string;
  private readonly apiKey?: string;
  private readonly accessToken?: string;
  private readonly timeoutMs: number;

  constructor(options: HireFlowClientOptions) {
    this.baseUrl = options.baseUrl.replace(/\/+$/, '');
    this.apiKey = options.apiKey;
    this.accessToken = options.accessToken;
    this.timeoutMs = options.timeoutMs ?? 10_000;
  }

  async request<T>(method: string, path: string, body?: unknown): Promise<T> {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), this.timeoutMs);
    const headers: Record<string, string> = { 'Content-Type': 'application/json' };
    if (this.apiKey) headers['X-API-Key'] = this.apiKey;
    if (this.accessToken) headers['Authorization'] = `Bearer ${this.accessToken}`;

    try {
      const res = await fetch(`${this.baseUrl}${path}`, {
        method,
        headers,
        body: body !== undefined ? JSON.stringify(body) : undefined,
        signal: controller.signal,
      });
      const json = await res.json().catch(() => ({}));
      if (!res.ok) {
        throw new HireFlowApiError(
          res.status,
          json.errorCode || `HTTP_${res.status}`,
          json.message || res.statusText,
          res.headers.get('X-Correlation-ID') || undefined
        );
      }
      return (json.data ?? json) as T;
    } finally {
      clearTimeout(timer);
    }
  }

  async *paginate<T>(path: string, size = 20): AsyncGenerator<T[], void, unknown> {
    let page = 0;
    while (true) {
      const sep = path.includes('?') ? '&' : '?';
      const res = await this.request<{ items: T[]; totalItems: number }>(
        'GET',
        `${path}${sep}page=${page}&size=${size}`
      );
      if (!res.items || res.items.length === 0) break;
      yield res.items;
      if ((page + 1) * size >= res.totalItems) break;
      page += 1;
    }
  }

  static verifyWebhookSignature(
    signingSecret: string,
    signatureHeader: string,
    rawBody: string,
    toleranceSeconds = 300
  ): boolean {
    const parts = Object.fromEntries(
      signatureHeader.split(',').map((p) => {
        const idx = p.trim().indexOf('=');
        return idx > 0 ? [p.trim().slice(0, idx), p.trim().slice(idx + 1)] : ['', ''];
      })
    );
    const ts = Number(parts.t);
    const v1 = parts.v1;
    if (!Number.isFinite(ts) || !v1) return false;
    if (Math.abs(Math.floor(Date.now() / 1000) - ts) > toleranceSeconds) return false;
    const expected = crypto
      .createHmac('sha256', signingSecret)
      .update(`${ts}.${rawBody}`, 'utf8')
      .digest('hex');
    const a = Buffer.from(expected, 'utf8');
    const b = Buffer.from(v1, 'utf8');
    return a.length === b.length && crypto.timingSafeEqual(a, b);
  }
}
