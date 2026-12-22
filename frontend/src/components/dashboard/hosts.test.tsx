import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import ApiKeyDialog from './ApiKeyDialog';
import HostsTab from './HostsTab';
import { host } from '../../test/fixtures';

function renderTab(overrides: Partial<Parameters<typeof HostsTab>[0]> = {}) {
  const props = {
    hosts: [host],
    metrics: [],
    readOnly: false,
    onToggleMonitoring: vi.fn(),
    onIssueKey: vi.fn().mockResolvedValue('nxk_secret'),
    onDelete: vi.fn().mockResolvedValue(true),
    ...overrides,
  };
  render(<HostsTab {...props} />);
  return props;
}

describe('HostsTab', () => {
  it('shows the new API key once after creating it', async () => {
    const props = renderTab();

    fireEvent.click(screen.getByRole('button', { name: 'Create API key' }));

    expect(await screen.findByDisplayValue('nxk_secret')).toBeInTheDocument();
    expect(props.onIssueKey).toHaveBeenCalledWith('host-1');
    fireEvent.click(screen.getByRole('button', { name: 'Done' }));
    await waitFor(() => expect(screen.queryByDisplayValue('nxk_secret')).not.toBeInTheDocument());
  });

  it('asks for confirmation before replacing an existing key', async () => {
    const props = renderTab({ hosts: [{ ...host, apiKeyConfigured: true }] });

    fireEvent.click(screen.getByRole('button', { name: 'New API key' }));
    expect(props.onIssueKey).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Create new key' }));

    expect(await screen.findByDisplayValue('nxk_secret')).toBeInTheDocument();
    expect(props.onIssueKey).toHaveBeenCalledTimes(1);
  });

  it('asks for confirmation before deleting a host', async () => {
    const props = renderTab();

    fireEvent.click(screen.getByRole('button', { name: 'Delete' }));
    expect(props.onDelete).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Delete host' }));

    await waitFor(() => expect(props.onDelete).toHaveBeenCalledWith('host-1'));
  });

  it('toggles monitoring', () => {
    const props = renderTab();

    fireEvent.click(screen.getByRole('button', { name: 'Pause monitoring' }));

    expect(props.onToggleMonitoring).toHaveBeenCalledWith('host-1', false);
  });

  it('shows no actions to a read-only user', () => {
    renderTab({ readOnly: true });

    expect(screen.queryByRole('button', { name: 'Delete' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Create API key' })).not.toBeInTheDocument();
  });
});

describe('ApiKeyDialog', () => {
  it('copies the key', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
    render(<ApiKeyDialog hostName="web-01" apiKey="nxk_secret" onClose={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: 'Copy key' }));

    await waitFor(() => expect(writeText).toHaveBeenCalledWith('nxk_secret'));
    expect(await screen.findByRole('button', { name: 'Copied' })).toBeInTheDocument();
  });
});
