import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import AdminConsole from '../pages/AdminConsole';
import DoctorWorkspace from '../pages/DoctorWorkspace';
import { adminApi, appointmentApi, doctorApi, prescriptionApi } from '../api/client';

vi.mock('../api/client', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    adminApi: {
      getOverview: vi.fn(),
      listDoctors: vi.fn(),
      listUsers: vi.fn(),
      listPayments: vi.fn(),
      getFeePolicy: vi.fn(),
      verifyDoctor: vi.fn(),
      exportAuditCsv: vi.fn(),
    },
    doctorApi: {
      getMyProfile: vi.fn(),
      getMySlots: vi.fn(),
      addSlot: vi.fn(),
      deleteSlot: vi.fn(),
      updateMyProfile: vi.fn(),
    },
    appointmentApi: { listMine: vi.fn() },
    prescriptionApi: { listMine: vi.fn() },
  };
});

describe('AdminConsole & DoctorWorkspace', () => {
  it('allows admin to verify pending doctors and export audit logs', async () => {
    const user = userEvent.setup();
    adminApi.getOverview.mockResolvedValue({
      totalUsers: 6,
      verifiedDoctors: 4,
      pendingDoctors: 1,
      totalAppointments: 3,
      totalPaidRevenue: 1730,
    });
    adminApi.listDoctors.mockResolvedValue([
      {
        id: 'd-pending',
        fullName: 'Dr. New Applicant',
        specialization: 'Orthopedics',
        medicalLicenseId: 'MCI-NEW-1',
        consultationFee: 600,
        verificationStatus: 'PENDING',
      },
    ]);
    adminApi.listUsers.mockResolvedValue([]);
    adminApi.listPayments.mockResolvedValue([]);
    adminApi.getFeePolicy.mockResolvedValue({
      policyName: 'Default',
      taxRatePercent: 5,
      serviceChargeFlat: 25,
      minConsultationFee: 100,
      maxConsultationFee: 10000,
    });
    adminApi.verifyDoctor.mockResolvedValue({});

    render(
      <MemoryRouter>
        <AdminConsole />
      </MemoryRouter>
    );

    expect(await screen.findByText('Dr. New Applicant')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Verify' }));
    await waitFor(() => {
      expect(adminApi.verifyDoctor).toHaveBeenCalledWith('d-pending', 'VERIFIED');
    });

    await user.click(screen.getByRole('button', { name: /Export Audit CSV/i }));
    expect(adminApi.exportAuditCsv).toHaveBeenCalled();
  });

  it('loads doctor workspace tabs and shows pending verification notice', async () => {
    const user = userEvent.setup();
    doctorApi.getMyProfile.mockResolvedValue({
      id: 'd1',
      fullName: 'Dr. Ananya Sharma',
      specialization: 'Cardiology',
      medicalLicenseId: 'MCI-1',
      consultationFee: 850,
      verificationStatus: 'PENDING',
    });
    doctorApi.getMySlots.mockResolvedValue([]);
    appointmentApi.listMine.mockResolvedValue([]);
    prescriptionApi.listMine.mockResolvedValue([]);

    render(
      <MemoryRouter>
        <DoctorWorkspace />
      </MemoryRouter>
    );

    expect(await screen.findByText(/pending Admin verification/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Availability Slots/i }));
    expect(screen.getByText(/Publish Availability Slot/i)).toBeInTheDocument();
  });
});
