import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import LandingPage from '../pages/LandingPage';
import Navbar from '../components/Navbar';
import ChatDrawer from '../components/ChatDrawer';
import { AuthProvider } from '../context/AuthContext';
import { doctorApi, messageApi } from '../api/client';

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
    doctorApi: { list: vi.fn() },
    messageApi: {
      getThread: vi.fn(),
      sendText: vi.fn(),
      markRead: vi.fn(),
      downloadAttachment: vi.fn(),
    },
    authApi: { login: vi.fn(), register: vi.fn(), me: vi.fn() },
  };
});

describe('LandingPage, Navbar & ChatDrawer', () => {
  it('renders LandingPage with verified doctors and Navbar', async () => {
    localStorage.clear();
    doctorApi.list.mockResolvedValue([
      {
        id: 'd1',
        fullName: 'Dr. Meera Nair',
        specialization: 'General Medicine',
        bio: 'Primary care specialist',
        consultationFee: 500,
        verificationStatus: 'VERIFIED',
      },
    ]);

    render(
      <MemoryRouter>
        <AuthProvider>
          <Navbar />
          <LandingPage />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Dr. Meera Nair')).toBeInTheDocument();
    expect(screen.getByText(/Virtual Clinical Consultations/i)).toBeInTheDocument();
  });

  it('loads consultation messages in ChatDrawer, marks read, and sends reply', async () => {
    localStorage.clear();
    Element.prototype.scrollIntoView = vi.fn();
    const user = userEvent.setup();

    messageApi.getThread.mockResolvedValue([
      {
        id: 'm1',
        consultationId: 'c1',
        senderUserId: 'doc-u1',
        senderName: 'Dr. Meera Nair',
        senderRole: 'DOCTOR',
        receiverUserId: 'pat-u1',
        body: 'Please share your temperature.',
        hasAttachment: false,
        read: true,
        sentAt: new Date().toISOString(),
      },
    ]);
    messageApi.markRead.mockResolvedValue({ markedRead: 1 });
    messageApi.sendText.mockResolvedValue({
      id: 'm2',
      consultationId: 'c1',
      senderUserId: 'pat-u1',
      senderName: 'Aarav',
      senderRole: 'PATIENT',
      receiverUserId: 'doc-u1',
      body: '99.4 F this morning.',
      hasAttachment: false,
      read: false,
      sentAt: new Date().toISOString(),
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <ChatDrawer
            consultation={{ id: 'c1', appointmentCode: 'APT-01', doctorName: 'Dr. Meera Nair', patientName: 'Aarav' }}
            onClose={vi.fn()}
          />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Please share your temperature.')).toBeInTheDocument();
    await user.type(screen.getByPlaceholderText(/Write a secure message/i), '99.4 F this morning.');
    await user.keyboard('{Enter}');

    await waitFor(() => {
      expect(messageApi.sendText).toHaveBeenCalledWith('c1', '99.4 F this morning.');
    });
  });
});
