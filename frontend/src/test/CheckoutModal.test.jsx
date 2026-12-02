import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import CheckoutModal from '../components/CheckoutModal';
import { billingApi } from '../api/client';

vi.mock('../api/client', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    billingApi: {
      checkout: vi.fn(),
    },
  };
});

const SAMPLE_PAYMENT = {
  id: 'pay-1',
  invoiceNumber: 'INV-20261202-ABC123',
  patientName: 'Aarav Kulkarni',
  doctorName: 'Dr. Ananya Sharma',
  baseFee: 850,
  taxAmount: 42.5,
  serviceCharge: 25,
  totalAmount: 917.5,
};

describe('CheckoutModal', () => {
  it('displays itemized fee breakdown, toggles UPI, handles error, and confirms payment', async () => {
    const user = userEvent.setup();
    const onSuccess = vi.fn();
    billingApi.checkout
      .mockRejectedValueOnce({
        response: { data: { status: 'FAILED', failureReason: 'Sandbox gateway declined the transaction' } },
      })
      .mockResolvedValueOnce({ ...SAMPLE_PAYMENT, status: 'PAID', transactionRefId: 'TXN-999' });

    render(<CheckoutModal payment={SAMPLE_PAYMENT} onClose={vi.fn()} onSuccess={onSuccess} />);

    expect(screen.getByText(/INV-20261202-ABC123/)).toBeInTheDocument();
    expect(screen.getByText('₹917.5')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /UPI Instant Pay/i }));
    await user.click(screen.getByLabelText(/Simulate declined payment/i));
    await user.click(screen.getByRole('button', { name: /Pay ₹917.5/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/Sandbox gateway declined/i);

    await user.click(screen.getByLabelText(/Simulate declined payment/i));
    await user.click(screen.getByRole('button', { name: /Pay ₹917.5/i }));

    await waitFor(() => {
      expect(onSuccess).toHaveBeenCalledWith(expect.objectContaining({ status: 'PAID' }));
    });
  });
});
