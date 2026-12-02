import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import App from '../App';
import VideoRoomPage from '../pages/VideoRoomPage';
import { AuthProvider } from '../context/AuthContext';
import { authApi, consultationApi, doctorApi } from '../api/client';

vi.mock('@stomp/stompjs', () => ({
  Client: vi.fn().mockImplementation(() => ({
    activate: vi.fn(),
    deactivate: vi.fn(),
    publish: vi.fn(),
    subscribe: vi.fn(),
  })),
}));

vi.mock('../api/client', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    authApi: { login: vi.fn(), register: vi.fn(), me: vi.fn() },
    doctorApi: { list: vi.fn() },
    consultationApi: { getByRoom: vi.fn(), start: vi.fn(), complete: vi.fn() },
  };
});

describe('App Routing & VideoRoomPage', () => {
  it('renders App root landing route and protects private routes', async () => {
    localStorage.clear();
    doctorApi.list.mockResolvedValue([]);

    render(
      <MemoryRouter initialEntries={['/patient']}>
        <App />
      </MemoryRouter>
    );

    expect(await screen.findByRole('button', { name: /Create Account/i })).toBeInTheDocument();
  });

  it('starts and completes consultation inside VideoRoomPage', async () => {
    const user = userEvent.setup();
    const doctorUser = { id: 'doc-u1', email: 'cardio@telehealth.in', fullName: 'Dr. Ananya', role: 'DOCTOR' };
    localStorage.setItem('thc_token', 'jwt-doc');
    localStorage.setItem('thc_user', JSON.stringify(doctorUser));
    authApi.me.mockResolvedValue(doctorUser);

    consultationApi.getByRoom.mockResolvedValue({
      id: 'c-1',
      appointmentId: 'a-1',
      appointmentCode: 'APT-01',
      doctorName: 'Dr. Ananya',
      patientName: 'Aarav',
      doctorSpecialization: 'Cardiology',
      reasonForVisit: 'Checkup',
      roomToken: 'thc-room-1',
      status: 'SCHEDULED',
      durationSeconds: 0,
    });
    consultationApi.start.mockResolvedValue({
      id: 'c-1',
      appointmentId: 'a-1',
      appointmentCode: 'APT-01',
      doctorName: 'Dr. Ananya',
      patientName: 'Aarav',
      doctorSpecialization: 'Cardiology',
      reasonForVisit: 'Checkup',
      roomToken: 'thc-room-1',
      status: 'IN_PROGRESS',
      startedAt: new Date().toISOString(),
      durationSeconds: 0,
    });
    consultationApi.complete.mockResolvedValue({
      id: 'c-1',
      appointmentId: 'a-1',
      appointmentCode: 'APT-01',
      doctorName: 'Dr. Ananya',
      patientName: 'Aarav',
      doctorSpecialization: 'Cardiology',
      reasonForVisit: 'Checkup',
      roomToken: 'thc-room-1',
      status: 'COMPLETED',
      durationSeconds: 120,
    });

    render(
      <MemoryRouter initialEntries={['/room/thc-room-1']}>
        <AuthProvider>
          <VideoRoomPage />
        </AuthProvider>
      </MemoryRouter>
    );

    const startBtn = await screen.findByRole('button', { name: /Start Consultation Session/i });
    await user.click(startBtn);
    await waitFor(() => expect(consultationApi.start).toHaveBeenCalledWith('c-1'));

    const completeBtn = await screen.findByRole('button', { name: /Complete & Log Duration/i });
    await user.type(screen.getByPlaceholderText(/Record symptoms/i), 'Vitals normal.');
    await user.click(completeBtn);
    await waitFor(() => expect(consultationApi.complete).toHaveBeenCalledWith('c-1', 'Vitals normal.'));
  });
});
