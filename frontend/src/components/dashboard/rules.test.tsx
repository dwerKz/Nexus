import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import RulesTab from './RulesTab';
import { host, rule } from '../../test/fixtures';
import { choose } from '../../test/helpers';

function renderTab(overrides: Partial<Pick<Parameters<typeof RulesTab>[0], 'rules' | 'readOnly'>> = {}) {
  const onToggle = vi.fn();
  const onSave = vi.fn().mockResolvedValue(true);
  const onDelete = vi.fn().mockResolvedValue(true);
  render(
    <RulesTab rules={[rule]} hosts={[host]} readOnly={false} {...overrides}
      onToggle={onToggle} onSave={onSave} onDelete={onDelete} />
  );
  return { onToggle, onSave, onDelete };
}

describe('RulesTab', () => {
  it('toggles a rule', () => {
    const props = renderTab();

    fireEvent.click(screen.getByLabelText('Disable CPU usage threshold'));

    expect(props.onToggle).toHaveBeenCalledWith(rule);
  });

  it('describes the thresholds and the scope', () => {
    renderTab({ rules: [{ ...rule, hostId: 'host-1' }] });

    expect(screen.getByText(/CPU above 90, RAM above 85/)).toBeInTheDocument();
    expect(screen.getByText('Only web-01')).toBeInTheDocument();
  });

  it('saves the edited thresholds of an existing rule', async () => {
    const props = renderTab();

    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    fireEvent.change(screen.getByLabelText('CPU above (%)'), { target: { value: '75' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save rule' }));

    await waitFor(() => expect(props.onSave).toHaveBeenCalledTimes(1));
    const saved = props.onSave.mock.calls[0][0];
    expect(saved.id).toBe('rule-1');
    expect(JSON.parse(saved.parametersJson)).toEqual({
      cpuThreshold: 75, ramThreshold: 85, diskThreshold: 90, apiResponseMsThreshold: 1000,
    });
    expect(saved.hostId).toBeNull();
  });

  it('rejects a threshold outside its range', async () => {
    const props = renderTab();

    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    fireEvent.change(screen.getByLabelText('CPU above (%)'), { target: { value: '150' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save rule' }));

    expect(await screen.findByText(/CPU above \(%\) must be a number between 1 and 100/)).toBeInTheDocument();
    expect(props.onSave).not.toHaveBeenCalled();
  });

  it('creates a rule for one host', async () => {
    const props = renderTab({ rules: [] });

    fireEvent.click(screen.getByRole('button', { name: 'New rule' }));
    fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'Busy web server' } });
    choose('Applies to', 'web-01');
    fireEvent.click(screen.getByRole('button', { name: 'Save rule' }));

    await waitFor(() => expect(props.onSave).toHaveBeenCalledTimes(1));
    const saved = props.onSave.mock.calls[0][0];
    expect(saved.id).toBeUndefined();
    expect(saved.name).toBe('Busy web server');
    expect(saved.hostId).toBe('host-1');
    expect(saved.category).toBe('INFRASTRUCTURE');
  });

  it('switches the fields when a security rule is created', async () => {
    const props = renderTab({ rules: [] });

    fireEvent.click(screen.getByRole('button', { name: 'New rule' }));
    fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'Brute force' } });
    choose('Category', 'Security');
    fireEvent.change(screen.getByLabelText('Failures to trigger'), { target: { value: '8' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save rule' }));

    await waitFor(() => expect(props.onSave).toHaveBeenCalledTimes(1));
    expect(JSON.parse(props.onSave.mock.calls[0][0].parametersJson)).toEqual({ failureThreshold: 8, windowMinutes: 5 });
  });

  it('asks for confirmation before deleting', async () => {
    const props = renderTab();

    fireEvent.click(screen.getByRole('button', { name: 'Delete' }));
    expect(props.onDelete).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Delete rule' }));

    await waitFor(() => expect(props.onDelete).toHaveBeenCalledWith('rule-1'));
  });

  it('offers no editing to a read-only user', () => {
    renderTab({ readOnly: true });

    expect(screen.queryByRole('button', { name: 'New rule' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Edit' })).not.toBeInTheDocument();
    expect(screen.getByLabelText('Disable CPU usage threshold')).toBeDisabled();
  });
});
