import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import AuthPage from '../pages/AuthPage';
import { AuthProvider } from '../context/AuthContext';
import { authApi } from '../api/client';

vi.mock('../api/client', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    authApi: {
      login: vi.fn(),
      register: vi.fn(),
      me: vi.fn(),
    },
  };
});

describe('AuthPage', () => {
  it('switches between login and registration with role selection and submits login', async () => {
    const user = userEvent.setup();
    const userPayload = { id: 'u1', email: 'patient@telehealth.in', fullName: 'Aarav', role: 'PATIENT' };
    authApi.login.mockResolvedValueOnce({ token: 'jwt-123', user: userPayload });
    authApi.me.mockResolvedValue(userPayload);

    render(
      <MemoryRouter>
        <AuthProvider>
          <AuthPage />
        </AuthProvider>
      </MemoryRouter>
    );

    await user.click(screen.getByRole('button', { name: /create account/i }));
    expect(screen.getByRole('button', { name: 'DOCTOR' })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'DOCTOR' }));
    expect(screen.getByText(/Doctor Onboarding Details/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Sign In' }));
    await user.type(screen.getByPlaceholderText('name@example.com'), 'patient@telehealth.in');
    await user.type(screen.getByPlaceholderText('••••••••'), 'ThcDemo@2026');
    const signInButtons = screen.getAllByRole('button', { name: /^Sign In$/i });
    await user.click(signInButtons[signInButtons.length - 1]);

    await waitFor(() => {
      expect(authApi.login).toHaveBeenCalledWith({
        email: 'patient@telehealth.in',
        password: 'ThcDemo@2026',
      });
    });
  });
});
