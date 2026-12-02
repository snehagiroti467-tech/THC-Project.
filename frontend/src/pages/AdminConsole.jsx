import React, { useEffect, useState } from 'react';
import { Download, IndianRupee, Settings, ShieldCheck, Users } from 'lucide-react';
import { adminApi, billingApi, extractErrorMessage } from '../api/client';
import StatusBadge from '../components/StatusBadge';

export default function AdminConsole() {
  const [tab, setTab] = useState('doctors');
  const [overview, setOverview] = useState(null);
  const [doctors, setDoctors] = useState([]);
  const [users, setUsers] = useState([]);
  const [payments, setPayments] = useState([]);
  const [policy, setPolicy] = useState(null);
  const [banner, setBanner] = useState({ type: '', text: '' });

  const loadAll = async () => {
    try {
      const [ov, docs, usrs, pays, pol] = await Promise.all([
        adminApi.getOverview(),
        adminApi.listDoctors(),
        adminApi.listUsers(),
        adminApi.listPayments(),
        adminApi.getFeePolicy(),
      ]);
      setOverview(ov);
      setDoctors(docs);
      setUsers(usrs);
      setPayments(pays);
      setPolicy(pol);
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err, 'Failed to load admin console.') });
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleVerifyDoctor = async (doctorId, status) => {
    try {
      await adminApi.verifyDoctor(doctorId, status);
      await loadAll();
      setBanner({ type: 'success', text: `Doctor verification status updated to ${status}.` });
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  const handleToggleUser = async (userId, active) => {
    try {
      await adminApi.setUserActive(userId, active);
      await loadAll();
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  const handleSavePolicy = async (e) => {
    e.preventDefault();
    try {
      const updated = await adminApi.updateFeePolicy({
        policyName: policy.policyName,
        taxRatePercent: Number(policy.taxRatePercent),
        serviceChargeFlat: Number(policy.serviceChargeFlat),
        minConsultationFee: Number(policy.minConsultationFee),
        maxConsultationFee: Number(policy.maxConsultationFee),
      });
      setPolicy(updated);
      setBanner({ type: 'success', text: 'Consultation fee and tax policy saved.' });
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  const handleRefund = async (paymentId) => {
    try {
      await billingApi.refund(paymentId);
      await loadAll();
      setBanner({ type: 'success', text: 'Payment refunded.' });
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  return (
    <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Admin Governance Console</h1>
          <p className="text-sm text-slate-600">
            Verify doctor credentials, govern platform users, configure fee policies &amp; export audit trails
          </p>
        </div>
        <button
          onClick={() => adminApi.exportAuditCsv()}
          className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2 text-xs font-bold text-white hover:bg-slate-800"
        >
          <Download className="h-4 w-4" /> Export Audit CSV
        </button>
      </div>

      {overview && (
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <div className="text-xs font-semibold text-slate-500">Total Users</div>
            <div className="mt-1 text-2xl font-extrabold text-slate-900">{overview.totalUsers}</div>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <div className="text-xs font-semibold text-slate-500">Verified / Pending Doctors</div>
            <div className="mt-1 text-2xl font-extrabold text-brand-700">
              {overview.verifiedDoctors} / <span className="text-amber-600">{overview.pendingDoctors}</span>
            </div>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <div className="text-xs font-semibold text-slate-500">Appointments</div>
            <div className="mt-1 text-2xl font-extrabold text-slate-900">{overview.totalAppointments}</div>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <div className="text-xs font-semibold text-slate-500">Paid Revenue</div>
            <div className="mt-1 text-2xl font-extrabold text-emerald-700">₹{overview.totalPaidRevenue}</div>
          </div>
        </div>
      )}

      {banner.text && (
        <div
          role="alert"
          className={`rounded-xl px-4 py-3 text-sm font-medium border ${
            banner.type === 'error'
              ? 'border-rose-200 bg-rose-50 text-rose-700'
              : 'border-emerald-200 bg-emerald-50 text-emerald-700'
          }`}
        >
          {banner.text}
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        {[
          { id: 'doctors', label: 'Doctor Verification', icon: ShieldCheck },
          { id: 'users', label: 'Users', icon: Users },
          { id: 'policy', label: 'Fee Policy', icon: Settings },
          { id: 'ledger', label: 'Billing Ledger', icon: IndianRupee },
        ].map(({ id, label, icon: Icon }) => (
          <button
            key={id}
            onClick={() => setTab(id)}
            className={`inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold ${
              tab === id ? 'bg-brand-600 text-white' : 'border border-slate-200 bg-white text-slate-700'
            }`}
          >
            <Icon className="h-3.5 w-3.5" />
            {label}
          </button>
        ))}
      </div>

      {tab === 'doctors' && (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm">
          <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
            <thead className="bg-slate-50 uppercase text-slate-600">
              <tr>
                <th className="px-4 py-3">Doctor</th>
                <th className="px-4 py-3">Specialization</th>
                <th className="px-4 py-3">License</th>
                <th className="px-4 py-3">Fee</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {doctors.map((d) => (
                <tr key={d.id}>
                  <td className="px-4 py-3 font-semibold text-slate-900">{d.fullName}</td>
                  <td className="px-4 py-3">{d.specialization}</td>
                  <td className="px-4 py-3 font-mono">{d.medicalLicenseId}</td>
                  <td className="px-4 py-3">₹{d.consultationFee}</td>
                  <td className="px-4 py-3"><StatusBadge status={d.verificationStatus} /></td>
                  <td className="px-4 py-3 text-right space-x-2">
                    {d.verificationStatus !== 'VERIFIED' && (
                      <button
                        onClick={() => handleVerifyDoctor(d.id, 'VERIFIED')}
                        className="rounded-lg bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700"
                      >
                        Verify
                      </button>
                    )}
                    {d.verificationStatus !== 'SUSPENDED' && (
                      <button
                        onClick={() => handleVerifyDoctor(d.id, 'SUSPENDED')}
                        className="rounded-lg border border-rose-200 px-2.5 py-1 text-xs font-semibold text-rose-600 hover:bg-rose-50"
                      >
                        Suspend
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'users' && (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm">
          <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
            <thead className="bg-slate-50 uppercase text-slate-600">
              <tr>
                <th className="px-4 py-3">Name</th>
                <th className="px-4 py-3">Email</th>
                <th className="px-4 py-3">Role</th>
                <th className="px-4 py-3">Active</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {users.map((u) => (
                <tr key={u.id}>
                  <td className="px-4 py-3 font-semibold text-slate-900">{u.fullName}</td>
                  <td className="px-4 py-3">{u.email}</td>
                  <td className="px-4 py-3 font-semibold">{u.role}</td>
                  <td className="px-4 py-3">{u.active ? 'Active' : 'Suspended'}</td>
                  <td className="px-4 py-3 text-right">
                    <button
                      onClick={() => handleToggleUser(u.id, !u.active)}
                      className="rounded-lg border border-slate-200 px-3 py-1 text-xs font-semibold hover:bg-slate-50"
                    >
                      {u.active ? 'Deactivate' : 'Activate'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'policy' && policy && (
        <form onSubmit={handleSavePolicy} className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4 max-w-xl">
          <h2 className="text-lg font-bold text-slate-900">Consultation Fee &amp; Tax Policy</h2>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Policy Name</label>
            <input
              required
              value={policy.policyName}
              onChange={(e) => setPolicy({ ...policy, policyName: e.target.value })}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Tax Rate (%)</label>
              <input
                type="number"
                step="0.01"
                value={policy.taxRatePercent}
                onChange={(e) => setPolicy({ ...policy, taxRatePercent: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Service Charge (INR)</label>
              <input
                type="number"
                step="0.01"
                value={policy.serviceChargeFlat}
                onChange={(e) => setPolicy({ ...policy, serviceChargeFlat: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Min Fee (INR)</label>
              <input
                type="number"
                value={policy.minConsultationFee}
                onChange={(e) => setPolicy({ ...policy, minConsultationFee: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Max Fee (INR)</label>
              <input
                type="number"
                value={policy.maxConsultationFee}
                onChange={(e) => setPolicy({ ...policy, maxConsultationFee: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>
          <button type="submit" className="rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-bold text-white hover:bg-brand-700">
            Save Policy
          </button>
        </form>
      )}

      {tab === 'ledger' && (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm">
          <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
            <thead className="bg-slate-50 uppercase text-slate-600">
              <tr>
                <th className="px-4 py-3">Invoice</th>
                <th className="px-4 py-3">Patient</th>
                <th className="px-4 py-3">Doctor</th>
                <th className="px-4 py-3">Amount</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {payments.map((p) => (
                <tr key={p.id}>
                  <td className="px-4 py-3 font-mono font-semibold">{p.invoiceNumber}</td>
                  <td className="px-4 py-3">{p.patientName}</td>
                  <td className="px-4 py-3">{p.doctorName}</td>
                  <td className="px-4 py-3 font-bold">₹{p.totalAmount}</td>
                  <td className="px-4 py-3"><StatusBadge status={p.status} /></td>
                  <td className="px-4 py-3 text-right">
                    {p.status === 'PAID' && (
                      <button
                        onClick={() => handleRefund(p.id)}
                        className="rounded-lg border border-rose-200 px-2.5 py-1 text-xs font-semibold text-rose-600 hover:bg-rose-50"
                      >
                        Refund
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
