import { describe, expect, it } from 'vitest';
import { appendUnique, mergeById } from './usePagedList';

interface Item { id: string; status: string }

describe('mergeById', () => {
  it('puts fresh items first and keeps the older ones that were not refreshed', () => {
    const existing: Item[] = [{ id: 'a', status: 'OPEN' }, { id: 'b', status: 'OPEN' }];
    const fresh: Item[] = [{ id: 'c', status: 'OPEN' }, { id: 'a', status: 'RESOLVED' }];

    expect(mergeById(fresh, existing)).toEqual([
      { id: 'c', status: 'OPEN' },
      { id: 'a', status: 'RESOLVED' },
      { id: 'b', status: 'OPEN' },
    ]);
  });
});

describe('appendUnique', () => {
  it('adds only the items that are not loaded yet', () => {
    const existing: Item[] = [{ id: 'a', status: 'OPEN' }];
    const next: Item[] = [{ id: 'a', status: 'OPEN' }, { id: 'b', status: 'OPEN' }];

    expect(appendUnique(existing, next).map((item) => item.id)).toEqual(['a', 'b']);
  });
});
