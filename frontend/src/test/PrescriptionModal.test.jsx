import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import PrescriptionModal from '../components/PrescriptionModal';
import { prescriptionApi } from '../api/client';

vi.mock('../api/client', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    prescriptionApi: {
      create: vi.fn(),
      downloadPdf: vi.fn(),
    },
  };
});

describe('PrescriptionModal', () => {
  it('submits digital prescription in create mode and triggers PDF download in view mode', async () => {
    const user = userEvent.setup();
    const onCreated = vi.fn();
    prescriptionApi.create.mockResolvedValueOnce({ id: 'rx-1', prescriptionNumber: 'RX-20261202-001' });

    const { rerender } = render(
      <PrescriptionModal
        mode="create"
        appointment={{ id: 'appt-1', patientName: 'Riya Sen' }}
        onClose={vi.fn()}
        onCreated={onCreated}
      />
    );

    await user.type(screen.getByPlaceholderText(/Primary assessment/i), 'Viral pharyngitis');
    await user.type(screen.getByPlaceholderText('Drug name'), 'Paracetamol');
    await user.type(screen.getByPlaceholderText('Dosage (500mg)'), '500mg');
    await user.type(screen.getByPlaceholderText('Freq (1-0-1)'), '1-0-1');
    await user.type(screen.getByPlaceholderText('Duration (5 days)'), '3 days');
    await user.click(screen.getByRole('button', { name: /Issue Prescription/i }));

    await waitFor(() => {
      expect(prescriptionApi.create).toHaveBeenCalled();
      expect(onCreated).toHaveBeenCalled();
    });

    rerender(
      <PrescriptionModal
        mode="view"
        prescription={{
          id: 'rx-1',
          prescriptionNumber: 'RX-20261202-001',
          doctorName: 'Dr. Meera Nair',
          doctorSpecialization: 'General Medicine',
          medicalLicenseId: 'MCI-1',
          patientName: 'Riya Sen',
          appointmentCode: 'APT-001',
          diagnosisNotes: 'Viral pharyngitis',
          medications: [
            { drugName: 'Paracetamol', dosage: '500mg', frequency: '1-0-1', duration: '3 days', instructions: 'After food' },
          ],
        }}
        onClose={vi.fn()}
      />
    );

    expect(screen.getByText('Paracetamol')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Download PDF/i }));
    expect(prescriptionApi.downloadPdf).toHaveBeenCalledWith('rx-1', 'RX-20261202-001');
  });
});
