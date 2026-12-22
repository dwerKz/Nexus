import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import AlertsTab from './AlertsTab';
import IncidentsTab from './IncidentsTab';
import { alert, host, incident } from '../../test/fixtures';
import { choose } from '../../test/helpers';

describe('AlertsTab', () => {
  it('lists the alerts with the host name', () => {
    render(<AlertsTab alerts={[alert]} hosts={[host]} hasMore={false} onLoadMore={vi.fn()} onStatus={vi.fn()} />);

    expect(screen.getByText('Infrastructure threshold exceeded')).toBeInTheDocument();
    expect(screen.getByText(/on web-01/)).toBeInTheDocument();
  });

  it('reports a status change', () => {
    const onStatus = vi.fn();
    render(<AlertsTab alerts={[alert]} hosts={[host]} hasMore={false} onLoadMore={vi.fn()} onStatus={onStatus} />);

    choose('Status', 'Acknowledged');

    expect(onStatus).toHaveBeenCalledWith('alert-1', 'ACKNOWLEDGED');
  });

  it('does not let a read-only user change the status', () => {
    render(<AlertsTab alerts={[alert]} hosts={[host]} hasMore={false} readOnly onLoadMore={vi.fn()} onStatus={vi.fn()} />);

    expect(screen.getByRole('combobox', { name: 'Status' })).toHaveAttribute('aria-disabled', 'true');
  });

  it('offers to load more only when there are more pages', () => {
    const onLoadMore = vi.fn();
    const { rerender } = render(
      <AlertsTab alerts={[alert]} hosts={[host]} hasMore={false} onLoadMore={onLoadMore} onStatus={vi.fn()} />
    );
    expect(screen.queryByRole('button', { name: 'Load more' })).not.toBeInTheDocument();

    rerender(<AlertsTab alerts={[alert]} hosts={[host]} hasMore onLoadMore={onLoadMore} onStatus={vi.fn()} />);
    fireEvent.click(screen.getByRole('button', { name: 'Load more' }));

    expect(onLoadMore).toHaveBeenCalledTimes(1);
  });

  it('explains when there are no alerts', () => {
    render(<AlertsTab alerts={[]} hosts={[]} hasMore={false} onLoadMore={vi.fn()} onStatus={vi.fn()} />);

    expect(screen.getByText(/No alerts/)).toBeInTheDocument();
  });
});

describe('IncidentsTab', () => {
  it('shows the number of related events', () => {
    render(<IncidentsTab incidents={[incident]} hasMore={false} onLoadMore={vi.fn()} onStatus={vi.fn()} />);

    expect(screen.getByText(/2 related events/)).toBeInTheDocument();
  });

  it('reports a status change', () => {
    const onStatus = vi.fn();
    render(<IncidentsTab incidents={[incident]} hasMore={false} onLoadMore={vi.fn()} onStatus={onStatus} />);

    choose('Status', 'Resolved');

    expect(onStatus).toHaveBeenCalledWith('incident-1', 'RESOLVED');
  });
});
