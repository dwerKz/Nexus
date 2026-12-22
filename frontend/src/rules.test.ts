import { describe, expect, it } from 'vitest';
import { buildParametersJson, describeParameters, parseParameters, validateParameters } from './rules';
import { rule } from './test/fixtures';

describe('parseParameters', () => {
  it('reads the numbers of a rule', () => {
    expect(parseParameters('INFRASTRUCTURE', rule.parametersJson)).toEqual({
      cpuThreshold: '90', ramThreshold: '85', diskThreshold: '90', apiResponseMsThreshold: '1000',
    });
  });

  it('falls back to the defaults for missing or broken values', () => {
    expect(parseParameters('SECURITY', null)).toEqual({ failureThreshold: '5', windowMinutes: '5' });
    expect(parseParameters('SECURITY', 'not json')).toEqual({ failureThreshold: '5', windowMinutes: '5' });
    expect(parseParameters('SECURITY', '[1]')).toEqual({ failureThreshold: '5', windowMinutes: '5' });
    expect(parseParameters('SECURITY', '{"failureThreshold":"many"}').failureThreshold).toBe('5');
  });
});

describe('validateParameters', () => {
  it('accepts values inside the ranges', () => {
    expect(validateParameters('SECURITY', { failureThreshold: '3', windowMinutes: '10' })).toBeNull();
  });

  it('rejects empty, non numeric and out of range values', () => {
    expect(validateParameters('SECURITY', { failureThreshold: '', windowMinutes: '10' })).toMatch(/Failures to trigger/);
    expect(validateParameters('SECURITY', { failureThreshold: 'x', windowMinutes: '10' })).toMatch(/Failures to trigger/);
    expect(validateParameters('SECURITY', { failureThreshold: '3', windowMinutes: '0' })).toMatch(/Window/);
    expect(validateParameters('INFRASTRUCTURE', { ...parseParameters('INFRASTRUCTURE', null), cpuThreshold: '101' }))
      .toMatch(/CPU above/);
  });
});

describe('buildParametersJson', () => {
  it('writes numbers only', () => {
    const json = buildParametersJson('SECURITY', { failureThreshold: '4', windowMinutes: '15', ignored: 'x' });

    expect(JSON.parse(json)).toEqual({ failureThreshold: 4, windowMinutes: 15 });
  });
});

describe('describeParameters', () => {
  it('does not break on a category the console does not know', () => {
    expect(describeParameters({ ...rule, category: 'OTHER' as never })).toBe('');
  });

  it('summarises a rule for the list', () => {
    expect(describeParameters(rule)).toBe('CPU above 90, RAM above 85, Disk above 90, API response above 1000');
  });
});
