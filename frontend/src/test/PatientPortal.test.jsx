import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import PatientPortal from '../pages/PatientPortal';
import { appointmentApi, billingApi, doctorApi, patientApi, prescriptionApi } from '../api/client';

vi.mock('../api/client', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    doctorApi: { list: vi.fn(), getSlots: vi.fn() },
    appointmentApi: { listMine: vi.fn(), book: vi.fn(), cancel: vi.fn() },
    prescriptionApi: { listMine: vi.fn(), downloadPdf: vi.fn() },
    billingApi: { listPayments: vi.fn(), getPolicy: vi.fn(), checkout: vi.fn(), downloadReceipt: vi.fn() },
    patientApi: { getMyProfile: vi.fn(), updateMyProfile: vi.fn() },
  };
});

describe('PatientPortal', () => {
  it('loads verified doctors, fetches available slots, and books an appointment', async () => {
    const user = userEvent.setup();
    doctorApi.list.mockResolvedValue([
      {
        id: 'doc-1',
        fullName: 'Dr. Ananya Sharma',
        specialization: 'Cardiology',
        yearsExperience: 11,
        qualifications: 'MD, DM',
        bio: 'Preventive cardiology',
        consultationFee: 850,
        verificationStatus: 'VERIFIED',
      },
    ]);
    doctorApi.getSlots.mockResolvedValue([
      { id: 'slot-1', doctorId: 'doc-1', slotDate: '2026-12-05', startTime: '10:00:00', endTime: '10:30:00', available: true },
    ]);
    appointmentApi.listMine.mockResolvedValue([]);
    prescriptionApi.listMine.mockResolvedValue([]);
    billingApi.listPayments.mockResolvedValue([]);
    billingApi.getPolicy.mockResolvedValue({ taxRatePercent: 5, serviceChargeFlat: 25 });
    patientApi.getMyProfile.mockResolvedValue({ id: 'pat-1', fullName: 'Aarav Kulkarni' });
    appointmentApi.book.mockResolvedValue({
      id: 'appt-1',
      appointmentCode: 'APT-123',
      paymentId: null,
      status: 'PENDING_PAYMENT',
    });

    render(
      <MemoryRouter>
        <PatientPortal />
      </MemoryRouter>
    );

    const docHeading = await screen.findByText('Dr. Ananya Sharma');
    await user.click(docHeading);

    const slotBtn = await screen.findByRole('button', { name: /10:00 – 10:30/i });
    await user.click(slotBtn);
    await user.type(screen.getByPlaceholderText(/Describe primary symptoms/i), 'Routine heart checkup');
    await user.click(screen.getByRole('button', { name: /Book & Proceed to Payment/i }));

    await waitFor(() => {
      expect(appointmentApi.book).toHaveBeenCalledWith({
        doctorId: 'doc-1',
        slotId: 'slot-1',
        reasonForVisit: 'Routine heart checkup',
      });
    });
  });
});
