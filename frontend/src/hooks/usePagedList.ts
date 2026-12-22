import { useCallback, useRef, useState } from 'react';
import type { AuthSession } from '../api';
import { request } from '../api';

export const PAGE_SIZE = 50;

export function mergeById<T extends { id: string }>(fresh: T[], existing: T[]): T[] {
  const known = new Set(fresh.map((item) => item.id));
  return [...fresh, ...existing.filter((item) => !known.has(item.id))];
}

export function appendUnique<T extends { id: string }>(existing: T[], next: T[]): T[] {
  const known = new Set(existing.map((item) => item.id));
  return [...existing, ...next.filter((item) => !known.has(item.id))];
}

export function usePagedList<T extends { id: string }>(path: string, session: AuthSession) {
  const [items, setItems] = useState<T[]>([]);
  const [hasMore, setHasMore] = useState(false);
  const lastPage = useRef(0);

  const refresh = useCallback(async () => {
    const first = await request<T[]>(`${path}?page=0&size=${PAGE_SIZE}`, session);
    setItems((current) => mergeById(first, current));
    if (lastPage.current === 0) {
      setHasMore(first.length === PAGE_SIZE);
    }
  }, [path, session]);

  const loadMore = useCallback(async () => {
    const page = lastPage.current + 1;
    const next = await request<T[]>(`${path}?page=${page}&size=${PAGE_SIZE}`, session);
    lastPage.current = page;
    setItems((current) => appendUnique(current, next));
    setHasMore(next.length === PAGE_SIZE);
  }, [path, session]);

  const replace = useCallback((item: T) => {
    setItems((current) => current.map((existing) => (existing.id === item.id ? item : existing)));
  }, []);

  return { items, hasMore, refresh, loadMore, replace };
}
