import type { DetectionRule } from './api';

export type RuleCategory = DetectionRule['category'];

export interface ParameterField {
  key: string;
  label: string;
  min: number;
  max: number;
  fallback: string;
}

export const PARAMETER_FIELDS: Record<RuleCategory, ParameterField[]> = {
  INFRASTRUCTURE: [
    { key: 'cpuThreshold', label: 'CPU above (%)', min: 1, max: 100, fallback: '90' },
    { key: 'ramThreshold', label: 'RAM above (%)', min: 1, max: 100, fallback: '90' },
    { key: 'diskThreshold', label: 'Disk above (%)', min: 1, max: 100, fallback: '90' },
    { key: 'apiResponseMsThreshold', label: 'API response above (ms)', min: 1, max: 600000, fallback: '1000' },
  ],
  SECURITY: [
    { key: 'failureThreshold', label: 'Failures to trigger', min: 1, max: 1000, fallback: '5' },
    { key: 'windowMinutes', label: 'Window (minutes)', min: 1, max: 1440, fallback: '5' },
  ],
};

function fieldsOf(category: RuleCategory): ParameterField[] {
  return PARAMETER_FIELDS[category] ?? [];
}

export function parseParameters(category: RuleCategory, json: string | null): Record<string, string> {
  let parsed: Record<string, unknown> = {};
  try {
    const value = JSON.parse(json || '{}');
    if (value && typeof value === 'object' && !Array.isArray(value)) {
      parsed = value as Record<string, unknown>;
    }
  } catch {
    parsed = {};
  }
  const values: Record<string, string> = {};
  for (const field of fieldsOf(category)) {
    const raw = parsed[field.key];
    values[field.key] = typeof raw === 'number' ? String(raw) : field.fallback;
  }
  return values;
}

export function validateParameters(category: RuleCategory, values: Record<string, string>): string | null {
  for (const field of fieldsOf(category)) {
    const number = Number(values[field.key]);
    if (values[field.key] === '' || !Number.isFinite(number) || number < field.min || number > field.max) {
      return `${field.label} must be a number between ${field.min} and ${field.max}`;
    }
  }
  return null;
}

export function buildParametersJson(category: RuleCategory, values: Record<string, string>): string {
  const output: Record<string, number> = {};
  for (const field of fieldsOf(category)) {
    output[field.key] = Number(values[field.key]);
  }
  return JSON.stringify(output);
}

export function describeParameters(rule: DetectionRule): string {
  const values = parseParameters(rule.category, rule.parametersJson);
  return fieldsOf(rule.category).map((field) => `${field.label.replace(/ \(.*\)$/, '')} ${values[field.key]}`).join(', ');
}
