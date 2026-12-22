import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import type { AuditEntry } from '../../api';
import AuditTab from './AuditTab';
import DeadLetterBanner from './DeadLetterBanner';
import MaintenanceTab, { toLocalInput, windowState } from './MaintenanceTab';
import { host, maintenanceWindow } from '../../test/fixtures';
import { choose } from '../../test/helpers';

function renderTab(overrides: Partial<Parameters<typeof MaintenanceTab>[0]> = {}) {
  const props = {
    windows: [maintenanceWindow],
    hosts: [host],
    readOnly: false,
    onSchedule: vi.fn().mockResolvedValue(true),
    onCancel: vi.fn(),
    ...overrides,
  };
  render(<MaintenanceTab {...props} />);
  return props;
}

describe('MaintenanceTab', () => {
  it('lists the windows with the host and the reason', () => {
    renderTab();

    expect(screen.getByText('Kernel patching')).toBeInTheDocument();
    expect(screen.getByText('web-01')).toBeInTheDocument();
    expect(screen.getByText('Active')).toBeInTheDocument();
  });

  it('cancels a window', () => {
    const props = renderTab();

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(props.onCancel).toHaveBeenCalledWith('window-1');
  });

  it('schedules a window for one host', async () => {
    const props = renderTab({ windows: [] });

    choose('Hosts', 'web-01');
    fireEvent.change(screen.getByLabelText('Starts'), { target: { value: '2026-12-20T10:00' } });
    fireEvent.change(screen.getByLabelText('Ends'), { target: { value: '2026-12-20T12:00' } });
    fireEvent.change(screen.getByLabelText('Reason'), { target: { value: 'Upgrade' } });
    fireEvent.click(screen.getByRole('button', { name: 'Schedule window' }));

    await waitFor(() => expect(props.onSchedule).toHaveBeenCalledTimes(1));
    expect(props.onSchedule).toHaveBeenCalledWith({
      hostId: 'host-1', startsAt: '2026-12-20T10:00', endsAt: '2026-12-20T12:00', reason: 'Upgrade',
    });
  });

  it('refuses a window that ends before it starts', async () => {
    const props = renderTab({ windows: [] });

    fireEvent.change(screen.getByLabelText('Starts'), { target: { value: '2026-12-20T12:00' } });
    fireEvent.change(screen.getByLabelText('Ends'), { target: { value: '2026-12-20T10:00' } });
    fireEvent.click(screen.getByRole('button', { name: 'Schedule window' }));

    expect(await screen.findByText('The window must end after it starts')).toBeInTheDocument();
    expect(props.onSchedule).not.toHaveBeenCalled();
  });

  it('is read only for analysts', () => {
    renderTab({ readOnly: true });

    expect(screen.queryByRole('button', { name: 'Schedule window' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Cancel' })).not.toBeInTheDocument();
  });

  it('tells a started window from a future one', () => {
    const now = Date.parse('2026-12-18T12:00:00Z');

    expect(windowState({ ...maintenanceWindow, startsAt: '2026-12-18T11:00:00Z' }, now)).toBe('Active');
    expect(windowState({ ...maintenanceWindow, startsAt: '2026-12-18T13:00:00Z' }, now)).toBe('Scheduled');
  });

  it('formats a local date for the input', () => {
    expect(toLocalInput(new Date(2026, 11, 20, 9, 5))).toBe('2026-12-20T09:05');
  });
});

describe('DeadLetterBanner', () => {
  it('stays hidden without dead letters', () => {
    const { container } = render(<DeadLetterBanner count={0} readOnly={false} onReplay={vi.fn()} />);

    expect(container).toBeEmptyDOMElement();
  });

  it('offers a replay to administrators', () => {
    const onReplay = vi.fn();
    render(<DeadLetterBanner count={3} readOnly={false} onReplay={onReplay} />);

    expect(screen.getByText(/3 messages could not be processed/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Replay' }));

    expect(onReplay).toHaveBeenCalledTimes(1);
  });

  it('does not offer a replay to read-only users', () => {
    render(<DeadLetterBanner count={1} readOnly onReplay={vi.fn()} />);

    expect(screen.getByText(/1 message could not be processed/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Replay' })).not.toBeInTheDocument();
  });
});

describe('AuditTab', () => {
  const entry: AuditEntry = {
    id: 'a1', actor: 'admin-1', action: 'HOST_DELETED', targetType: 'HOST', targetId: 'h1',
    details: 'web-01', createdAt: '2026-12-18T10:00:00Z',
  };

  it('shows who changed what', () => {
    render(<AuditTab entries={[entry]} hasMore={false} onLoadMore={vi.fn()} />);

    expect(screen.getByText('web-01')).toBeInTheDocument();
    expect(screen.getByText(/by admin-1/)).toBeInTheDocument();
  });

  it('loads more entries', () => {
    const onLoadMore = vi.fn();
    render(<AuditTab entries={[entry]} hasMore onLoadMore={onLoadMore} />);

    fireEvent.click(screen.getByRole('button', { name: 'Load more' }));

    expect(onLoadMore).toHaveBeenCalledTimes(1);
  });

  it('says when nothing was changed', () => {
    render(<AuditTab entries={[]} hasMore={false} onLoadMore={vi.fn()} />);

    expect(screen.getByText('Nothing has been changed yet.')).toBeInTheDocument();
  });
});
