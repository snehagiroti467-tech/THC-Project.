import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  CalendarCheck,
  FileText,
  MessageSquare,
  Search,
  ShieldCheck,
  Stethoscope,
  Video,
} from 'lucide-react';
import { doctorApi } from '../api/client';
import { useAuth } from '../context/AuthContext';
import StatusBadge from '../components/StatusBadge';

export default function LandingPage() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const [doctors, setDoctors] = useState([]);
  const [search, setSearch] = useState('');
  const [demoLoading, setDemoLoading] = useState('');

  useEffect(() => {
    doctorApi.list({ verifiedOnly: true }).then(setDoctors).catch(() => {});
  }, []);

  const filtered = doctors.filter(
    (d) =>
      !search.trim() ||
      d.fullName.toLowerCase().includes(search.toLowerCase()) ||
      d.specialization.toLowerCase().includes(search.toLowerCase())
  );

  const quickDemoLogin = async (email, targetPath) => {
    setDemoLoading(email);
    try {
      await login(email, 'ThcDemo@2026');
      navigate(targetPath);
    } finally {
      setDemoLoading('');
    }
  };

  return (
    <div className="space-y-14 pb-16">
      <section className="bg-gradient-to-br from-brand-900 via-brand-700 to-teal-600 text-white">
        <div className="mx-auto grid max-w-7xl grid-cols-1 gap-10 px-4 py-14 sm:px-6 lg:grid-cols-12 lg:items-center">
          <div className="space-y-6 lg:col-span-7">
            <span className="inline-flex items-center gap-2 rounded-full bg-white/10 px-3.5 py-1 text-xs font-semibold tracking-wide text-teal-100 ring-1 ring-white/20">
              <ShieldCheck className="h-4 w-4" />
              Tele Health Connect (Project J23) • IEEE 830-1998 Compliant
            </span>
            <h1 className="text-3xl font-extrabold tracking-tight sm:text-5xl leading-tight">
              Virtual Clinical Consultations, Digital Prescriptions &amp; Transparent Billing.
            </h1>
            <p className="max-w-2xl text-base text-teal-50/90 sm:text-lg">
              Connect with verified specialists over encrypted WebRTC video rooms, receive instant PDF prescriptions, message doctors with lab attachments, and manage Card/UPI invoices in one unified portal.
            </p>
            <div className="flex flex-wrap gap-3">
              {user ? (
                <Link
                  to={user.role === 'DOCTOR' ? '/doctor' : user.role === 'ADMIN' ? '/admin' : '/patient'}
                  className="rounded-xl bg-white px-5 py-3 text-sm font-bold text-brand-900 shadow-lg hover:bg-teal-50"
                >
                  Go to Your Dashboard
                </Link>
              ) : (
                <>
                  <Link
                    to="/auth?mode=register"
                    className="rounded-xl bg-white px-5 py-3 text-sm font-bold text-brand-900 shadow-lg hover:bg-teal-50"
                  >
                    Book a Consultation
                  </Link>
                  <Link
                    to="/auth"
                    className="rounded-xl border border-white/30 bg-white/10 px-5 py-3 text-sm font-bold text-white hover:bg-white/20"
                  >
                    Sign In
                  </Link>
                </>
              )}
            </div>
          </div>

          <div className="rounded-2xl bg-white/10 p-6 backdrop-blur border border-white/20 space-y-4 lg:col-span-5">
            <h2 className="text-sm font-bold uppercase tracking-wider text-teal-100">
              Quick Demo Access (Evaluators)
            </h2>
            <p className="text-xs text-teal-50/80">
              Explore all three RBAC roles instantly using seeded accounts (password: <code>ThcDemo@2026</code>):
            </p>
            <div className="space-y-2.5">
              <button
                onClick={() => quickDemoLogin('patient@telehealth.in', '/patient')}
                disabled={Boolean(demoLoading)}
                className="w-full flex items-center justify-between rounded-xl bg-white px-4 py-3 text-left text-sm font-semibold text-slate-900 hover:bg-teal-50"
              >
                <span>Patient Portal (Aarav Kulkarni)</span>
                <span className="text-xs font-bold text-brand-700">
                  {demoLoading === 'patient@telehealth.in' ? 'Signing in...' : 'Launch →'}
                </span>
              </button>
              <button
                onClick={() => quickDemoLogin('cardio@telehealth.in', '/doctor')}
                disabled={Boolean(demoLoading)}
                className="w-full flex items-center justify-between rounded-xl bg-white/95 px-4 py-3 text-left text-sm font-semibold text-slate-900 hover:bg-teal-50"
              >
                <span>Doctor Workspace (Dr. Ananya Sharma)</span>
                <span className="text-xs font-bold text-brand-700">
                  {demoLoading === 'cardio@telehealth.in' ? 'Signing in...' : 'Launch →'}
                </span>
              </button>
              <button
                onClick={() => quickDemoLogin('admin@telehealth.in', '/admin')}
                disabled={Boolean(demoLoading)}
                className="w-full flex items-center justify-between rounded-xl bg-slate-900/80 px-4 py-3 text-left text-sm font-semibold text-white hover:bg-slate-900"
              >
                <span>Admin Console (Governance &amp; Ledger)</span>
                <span className="text-xs font-bold text-teal-300">
                  {demoLoading === 'admin@telehealth.in' ? 'Signing in...' : 'Launch →'}
                </span>
              </button>
            </div>
          </div>
        </div>
      </section>

      <section className="mx-auto max-w-7xl px-4 sm:px-6 grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
        {[
          { icon: CalendarCheck, title: 'Conflict-Free Booking', desc: 'Atomic slot reservation eliminates double-booking conflicts.' },
          { icon: Video, title: 'WebRTC Video Rooms', desc: 'Encrypted session tokens with audio, video & screen share.' },
          { icon: FileText, title: 'Digital PDF Rx', desc: 'Structured medication tables exportable as clinical PDFs.' },
          { icon: MessageSquare, title: 'Threaded Care Chat', desc: 'Real-time STOMP messaging with read receipts & lab uploads.' },
        ].map(({ icon: Icon, title, desc }) => (
          <div key={title} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <div className="mb-3 inline-flex h-10 w-10 items-center justify-center rounded-xl bg-brand-50 text-brand-700">
              <Icon className="h-5 w-5" />
            </div>
            <h3 className="text-base font-bold text-slate-900">{title}</h3>
            <p className="mt-1 text-sm text-slate-600">{desc}</p>
          </div>
        ))}
      </section>

      <section className="mx-auto max-w-7xl px-4 sm:px-6 space-y-6">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-2xl font-bold text-slate-900">Verified Specialists</h2>
            <p className="text-sm text-slate-600">Browse available doctors by specialization or consultation fee</p>
          </div>
          <div className="relative w-full sm:w-80">
            <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search specialization or doctor..."
              className="w-full rounded-xl border border-slate-300 bg-white pl-9 pr-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
            />
          </div>
        </div>

        <div className="grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-cols-4">
          {filtered.map((doc) => (
            <div key={doc.id} className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="space-y-2.5">
                <div className="flex items-start justify-between gap-2">
                  <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-50 text-brand-700">
                    <Stethoscope className="h-5 w-5" />
                  </div>
                  <StatusBadge status={doc.verificationStatus} />
                </div>
                <div>
                  <h3 className="text-base font-bold text-slate-900">{doc.fullName}</h3>
                  <p className="text-xs font-semibold text-brand-700">{doc.specialization}</p>
                </div>
                <p className="text-xs text-slate-600 line-clamp-3">{doc.bio || doc.qualifications}</p>
              </div>
              <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3">
                <div>
                  <div className="text-xs text-slate-500">Fee</div>
                  <div className="text-base font-bold text-slate-900">₹{doc.consultationFee}</div>
                </div>
                <Link
                  to={user?.role === 'PATIENT' ? '/patient' : '/auth'}
                  className="rounded-lg bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-700"
                >
                  Book Slot
                </Link>
              </div>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
