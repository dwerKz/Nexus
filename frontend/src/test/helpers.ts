import { fireEvent, screen, within } from '@testing-library/react';

export function choose(selectLabel: string, option: string) {
  fireEvent.mouseDown(screen.getByRole('combobox', { name: selectLabel }));
  fireEvent.click(within(screen.getByRole('listbox')).getByText(option));
}
