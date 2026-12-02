import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Calendar,
  CreditCard,
  Download,
  FileText,
  Heart,
  MessageSquare,
  Search,
  Video,
  XCircle,
} from 'lucide-react';
import {
  appointmentApi,
  billingApi,
  doctorApi,
  extractErrorMessage,
  patientApi,
  prescriptionApi,
} from '../api/client';
import StatusBadge from '../components/StatusBadge';
import CheckoutModal from '../components/CheckoutModal';
import PrescriptionModal from '../components/PrescriptionModal';
import ChatDrawer from '../components/ChatDrawer';

export default function PatientPortal() {
  const navigate = useNavigate();
  const [tab, setTab] = useState('book');
  const [doctors, setDoctors] = useState([]);
  const [specFilter, setSpecFilter] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedDoctor, setSelectedDoctor] = useState(null);
  const [slots, setSlots] = useState([]);
  const [selectedSlot, setSelectedSlot] = useState(null);
  const [reasonForVisit, setReasonForVisit] = useState('');
  const [policy, setPolicy] = useState(null);

  const [appointments, setAppointments] = useState([]);
  const [prescriptions, setPrescriptions] = useState([]);
  const [payments, setPayments] = useState([]);
  const [profile, setProfile] = useState(null);

  const [checkoutPayment, setCheckoutPayment] = useState(null);
  const [activeRx, setActiveRx] = useState(null);
  const [chatConsultation, setChatConsultation] = useState(null);

  const [banner, setBanner] = useState({ type: '', text: '' });
  const [bookingBusy, setBookingBusy] = useState(false);

  const loadAll = async () => {
    try {
      const [docs, appts, rxs, pays, prof, pol] = await Promise.all([
        doctorApi.list({ verifiedOnly: true }),
        appointmentApi.listMine(),
        prescriptionApi.listMine(),
        billingApi.listPayments(),
        patientApi.getMyProfile(),
        billingApi.getPolicy(),
      ]);
      setDoctors(docs);
      setAppointments(appts);
      setPrescriptions(rxs);
      setPayments(pays);
      setProfile(prof);
      setPolicy(pol);
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err, 'Failed to load patient workspace.') });
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleSelectDoctor = async (doc) => {
    setSelectedDoctor(doc);
    setSelectedSlot(null);
    try {
      const avail = await doctorApi.getSlots(doc.id);
      setSlots(avail);
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  const handleBook = async (e) => {
    e.preventDefault();
    if (!selectedDoctor || !selectedSlot) return;
    setBookingBusy(true);
    setBanner({ type: '', text: '' });
    try {
      const appt = await appointmentApi.book({
        doctorId: selectedDoctor.id,
        slotId: selectedSlot.id,
        reasonForVisit,
      });
      setReasonForVisit('');
      setSelectedSlot(null);
      await loadAll();
      if (appt.paymentId) {
        const payObj = {
          id: appt.paymentId,
          invoiceNumber: appt.invoiceNumber,
          patientName: appt.patientName,
          doctorName: appt.doctorName,
          baseFee: appt.consultationFee,
          taxAmount: ((appt.totalAmount - appt.consultationFee - (policy?.serviceChargeFlat || 0))).toFixed(2),
          serviceCharge: policy?.serviceChargeFlat || 25,
          totalAmount: appt.totalAmount,
        };
        const fullPay = await billingApi.listPayments().then((list) => list.find((p) => p.id === appt.paymentId));
        setCheckoutPayment(fullPay || payObj);
      }
      setBanner({ type: 'success', text: `Appointment ${appt.appointmentCode} reserved. Complete checkout to unlock video room.` });
      setTab('appointments');
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err, 'Could not complete booking.') });
    } finally {
      setBookingBusy(false);
    }
  };

  const handleCancel = async (apptId) => {
    try {
      await appointmentApi.cancel(apptId, 'Cancelled by patient');
      await loadAll();
      setBanner({ type: 'success', text: 'Appointment cancelled and any paid fee refunded.' });
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  const handleProfileSave = async (e) => {
    e.preventDefault();
    try {
      const updated = await patientApi.updateMyProfile({
        fullName: profile.fullName,
        phone: profile.phone || '',
        dateOfBirth: profile.dateOfBirth || null,
        gender: profile.gender || '',
        bloodGroup: profile.bloodGroup || '',
        address: profile.address || '',
        allergies: profile.allergies || '',
        medicalHistory: profile.medicalHistory || '',
        emergencyContactName: profile.emergencyContactName || '',
        emergencyContactPhone: profile.emergencyContactPhone || '',
        emergencyContactRelation: profile.emergencyContactRelation || '',
      });
      setProfile(updated);
      setBanner({ type: 'success', text: 'Health profile updated successfully.' });
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  const filteredDoctors = doctors.filter((d) => {
    const matchesSpec = !specFilter || d.specialization.toLowerCase().includes(specFilter.toLowerCase());
    const matchesQ =
      !searchQuery ||
      d.fullName.toLowerCase().includes(searchQuery.toLowerCase()) ||
      d.specialization.toLowerCase().includes(searchQuery.toLowerCase());
    return matchesSpec && matchesQ;
  });

  const groupedSlots = slots.reduce((acc, slot) => {
    (acc[slot.slotDate] = acc[slot.slotDate] || []).push(slot);
    return acc;
  }, {});

  const tabs = [
    { id: 'book', label: 'Book Consultation', icon: Calendar },
    { id: 'appointments', label: `Appointments (${appointments.length})`, icon: Video },
    { id: 'prescriptions', label: `Prescriptions (${prescriptions.length})`, icon: FileText },
    { id: 'billing', label: `Billing (${payments.length})`, icon: CreditCard },
    { id: 'profile', label: 'Health Profile', icon: Heart },
  ];

  return (
    <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Patient Portal</h1>
          <p className="text-sm text-slate-600">
            Book verified doctors, join video consultations, access PDF prescriptions &amp; manage receipts
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          {tabs.map(({ id, label, icon: Icon }) => (
            <button
              key={id}
              onClick={() => setTab(id)}
              className={`inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold transition ${
                tab === id
                  ? 'bg-brand-600 text-white shadow-sm'
                  : 'border border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
              }`}
            >
              <Icon className="h-3.5 w-3.5" />
              {label}
            </button>
          ))}
        </div>
      </div>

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

      {tab === 'book' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7 space-y-4">
            <div className="flex flex-col sm:flex-row gap-3">
              <div className="relative flex-1">
                <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Search doctor name or specialty..."
                  className="w-full rounded-xl border border-slate-300 bg-white pl-9 pr-3 py-2 text-sm"
                />
              </div>
              <select
                value={specFilter}
                onChange={(e) => setSpecFilter(e.target.value)}
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="">All Specializations</option>
                {[...new Set(doctors.map((d) => d.specialization))].map((s) => (
                  <option key={s} value={s}>{s}</option>
                ))}
              </select>
            </div>

            <div className="space-y-3">
              {filteredDoctors.map((doc) => (
                <div
                  key={doc.id}
                  onClick={() => handleSelectDoctor(doc)}
                  className={`cursor-pointer rounded-2xl border p-4 transition ${
                    selectedDoctor?.id === doc.id
                      ? 'border-brand-600 bg-brand-50/40 ring-2 ring-brand-500/20'
                      : 'border-slate-200 bg-white hover:border-brand-300'
                  }`}
                >
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <div className="flex items-center gap-2">
                        <h3 className="text-base font-bold text-slate-900">{doc.fullName}</h3>
                        <StatusBadge status={doc.verificationStatus} />
                      </div>
                      <p className="text-xs font-semibold text-brand-700">
                        {doc.specialization} • {doc.yearsExperience} yrs exp • {doc.qualifications}
                      </p>
                      <p className="mt-1 text-xs text-slate-600">{doc.bio}</p>
                    </div>
                    <div className="text-right shrink-0">
                      <div className="text-xs text-slate-500">Fee</div>
                      <div className="text-lg font-bold text-slate-900">₹{doc.consultationFee}</div>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="lg:col-span-5">
            <div className="sticky top-20 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm space-y-4">
              {!selectedDoctor ? (
                <p className="py-10 text-center text-sm text-slate-500">
                  Select a verified doctor on the left to browse available consultation slots.
                </p>
              ) : (
                <form onSubmit={handleBook} className="space-y-4">
                  <div>
                    <h3 className="text-base font-bold text-slate-900">Schedule with {selectedDoctor.fullName}</h3>
                    <p className="text-xs text-slate-500">{selectedDoctor.specialization} • Base Fee ₹{selectedDoctor.consultationFee}</p>
                  </div>

                  <div className="space-y-3 max-h-64 overflow-y-auto pr-1">
                    {Object.keys(groupedSlots).length === 0 ? (
                      <p className="text-xs text-amber-700 bg-amber-50 p-3 rounded-lg">
                        No open future slots available for this doctor right now.
                      </p>
                    ) : (
                      Object.entries(groupedSlots).map(([date, daySlots]) => (
                        <div key={date} className="space-y-1.5">
                          <div className="text-xs font-bold text-slate-700">{date}</div>
                          <div className="flex flex-wrap gap-2">
                            {daySlots.map((slot) => (
                              <button
                                key={slot.id}
                                type="button"
                                onClick={() => setSelectedSlot(slot)}
                                className={`rounded-lg border px-2.5 py-1.5 text-xs font-semibold transition ${
                                  selectedSlot?.id === slot.id
                                    ? 'border-brand-600 bg-brand-600 text-white'
                                    : 'border-slate-200 bg-slate-50 text-slate-700 hover:border-brand-400'
                                }`}
                              >
                                {slot.startTime.slice(0, 5)} – {slot.endTime.slice(0, 5)}
                              </button>
                            ))}
                          </div>
                        </div>
                      ))
                    )}
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-slate-700 mb-1">Reason for Visit *</label>
                    <textarea
                      required
                      rows={3}
                      value={reasonForVisit}
                      onChange={(e) => setReasonForVisit(e.target.value)}
                      placeholder="Describe primary symptoms or consultation purpose..."
                      className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>

                  {policy && (
                    <div className="rounded-xl bg-slate-50 p-3 text-xs text-slate-600 space-y-1">
                      <div className="flex justify-between">
                        <span>Base Fee</span>
                        <span>₹{selectedDoctor.consultationFee}</span>
                      </div>
                      <div className="flex justify-between">
                        <span>Tax ({policy.taxRatePercent}%) + Platform Charge</span>
                        <span>
                          ₹{((Number(selectedDoctor.consultationFee) * Number(policy.taxRatePercent)) / 100 + Number(policy.serviceChargeFlat)).toFixed(2)}
                        </span>
                      </div>
                    </div>
                  )}

                  <button
                    type="submit"
                    disabled={!selectedSlot || bookingBusy}
                    className="w-full rounded-xl bg-brand-600 py-2.5 text-sm font-bold text-white hover:bg-brand-700 disabled:opacity-50"
                  >
                    {bookingBusy ? 'Reserving Slot...' : 'Book & Proceed to Payment'}
                  </button>
                </form>
              )}
            </div>
          </div>
        </div>
      )}

      {tab === 'appointments' && (
        <div className="space-y-3">
          {appointments.length === 0 && (
            <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
              No appointments yet. Book a specialist in the first tab.
            </div>
          )}
          {appointments.map((a) => (
            <div key={a.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-xs font-mono font-bold text-slate-500">{a.appointmentCode}</span>
                  <StatusBadge status={a.status} />
                  {a.paymentStatus && <StatusBadge status={a.paymentStatus} />}
                </div>
                <h3 className="text-base font-bold text-slate-900">
                  {a.doctorName} <span className="text-xs font-normal text-slate-500">({a.doctorSpecialization})</span>
                </h3>
                <p className="text-xs text-slate-600">
                  {new Date(a.scheduledStart).toLocaleString()} • {a.reasonForVisit}
                </p>
              </div>

              <div className="flex flex-wrap gap-2">
                {a.status === 'PENDING_PAYMENT' && a.paymentId && (
                  <button
                    onClick={() => {
                      const p = payments.find((item) => item.id === a.paymentId);
                      if (p) setCheckoutPayment(p);
                    }}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-amber-500 px-3.5 py-2 text-xs font-bold text-white hover:bg-amber-600"
                  >
                    <CreditCard className="h-3.5 w-3.5" /> Pay Invoice (₹{a.totalAmount})
                  </button>
                )}
                {a.roomToken && a.status === 'CONFIRMED' && (
                  <button
                    onClick={() => navigate(`/room/${a.roomToken}`)}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-brand-600 px-3.5 py-2 text-xs font-bold text-white hover:bg-brand-700"
                  >
                    <Video className="h-3.5 w-3.5" /> Join Video Room
                  </button>
                )}
                {a.consultationId && (
                  <button
                    onClick={() =>
                      setChatConsultation({
                        id: a.consultationId,
                        appointmentCode: a.appointmentCode,
                        doctorName: a.doctorName,
                        patientName: a.patientName,
                      })
                    }
                    className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    <MessageSquare className="h-3.5 w-3.5 text-brand-600" /> Chat
                  </button>
                )}
                {(a.status === 'PENDING_PAYMENT' || a.status === 'CONFIRMED') && (
                  <button
                    onClick={() => handleCancel(a.id)}
                    className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-3 py-2 text-xs font-semibold text-rose-600 hover:bg-rose-50"
                  >
                    <XCircle className="h-3.5 w-3.5" /> Cancel
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      {tab === 'prescriptions' && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {prescriptions.length === 0 && (
            <div className="md:col-span-2 rounded-2xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
              No digital prescriptions issued yet.
            </div>
          )}
          {prescriptions.map((rx) => (
            <div key={rx.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm space-y-3">
              <div className="flex items-start justify-between">
                <div>
                  <span className="text-xs font-mono font-bold text-brand-700">{rx.prescriptionNumber}</span>
                  <h3 className="text-base font-bold text-slate-900">{rx.doctorName}</h3>
                  <p className="text-xs text-slate-500">{rx.doctorSpecialization} • {new Date(rx.issuedAt).toLocaleDateString()}</p>
                </div>
                <div className="flex gap-2">
                  <button
                    onClick={() => setActiveRx(rx)}
                    className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    View
                  </button>
                  <button
                    onClick={() => prescriptionApi.downloadPdf(rx.id, rx.prescriptionNumber)}
                    className="inline-flex items-center gap-1 rounded-lg bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-700"
                  >
                    <Download className="h-3.5 w-3.5" /> PDF
                  </button>
                </div>
              </div>
              <p className="text-xs text-slate-700 line-clamp-2">{rx.diagnosisNotes}</p>
              <div className="text-xs font-semibold text-slate-500">{rx.medications.length} medication(s) prescribed</div>
            </div>
          ))}
        </div>
      )}

      {tab === 'billing' && (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm">
          <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
            <thead className="bg-slate-50 text-slate-600 uppercase">
              <tr>
                <th className="px-4 py-3">Invoice</th>
                <th className="px-4 py-3">Doctor</th>
                <th className="px-4 py-3">Total</th>
                <th className="px-4 py-3">Method / Ref</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {payments.map((p) => (
                <tr key={p.id}>
                  <td className="px-4 py-3 font-mono font-semibold text-slate-900">{p.invoiceNumber}</td>
                  <td className="px-4 py-3">{p.doctorName}</td>
                  <td className="px-4 py-3 font-bold">₹{p.totalAmount}</td>
                  <td className="px-4 py-3 text-slate-600">
                    {p.maskedPaymentAccount || '-'} {p.transactionRefId ? `(${p.transactionRefId})` : ''}
                  </td>
                  <td className="px-4 py-3"><StatusBadge status={p.status} /></td>
                  <td className="px-4 py-3 text-right space-x-2">
                    {(p.status === 'PENDING' || p.status === 'FAILED') && (
                      <button
                        onClick={() => setCheckoutPayment(p)}
                        className="rounded-lg bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-700"
                      >
                        Pay Now
                      </button>
                    )}
                    <button
                      onClick={() => billingApi.downloadReceipt(p.id, p.invoiceNumber)}
                      className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <Download className="h-3.5 w-3.5" /> Receipt
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'profile' && profile && (
        <form onSubmit={handleProfileSave} className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4 max-w-3xl">
          <h2 className="text-lg font-bold text-slate-900">Patient Health Profile</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Full Name</label>
              <input
                required
                value={profile.fullName || ''}
                onChange={(e) => setProfile({ ...profile, fullName: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Phone</label>
              <input
                value={profile.phone || ''}
                onChange={(e) => setProfile({ ...profile, phone: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Date of Birth</label>
              <input
                type="date"
                value={profile.dateOfBirth || ''}
                onChange={(e) => setProfile({ ...profile, dateOfBirth: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Blood Group</label>
              <input
                value={profile.bloodGroup || ''}
                onChange={(e) => setProfile({ ...profile, bloodGroup: e.target.value })}
                placeholder="O+, A+, B-..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Gender</label>
              <select
                value={profile.gender || ''}
                onChange={(e) => setProfile({ ...profile, gender: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="">Select</option>
                <option value="MALE">Male</option>
                <option value="FEMALE">Female</option>
                <option value="OTHER">Other</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Address</label>
              <input
                value={profile.address || ''}
                onChange={(e) => setProfile({ ...profile, address: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Allergies</label>
            <textarea
              rows={2}
              value={profile.allergies || ''}
              onChange={(e) => setProfile({ ...profile, allergies: e.target.value })}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Medical History</label>
            <textarea
              rows={2}
              value={profile.medicalHistory || ''}
              onChange={(e) => setProfile({ ...profile, medicalHistory: e.target.value })}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <input
              placeholder="Emergency Contact Name"
              value={profile.emergencyContactName || ''}
              onChange={(e) => setProfile({ ...profile, emergencyContactName: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              placeholder="Emergency Contact Phone"
              value={profile.emergencyContactPhone || ''}
              onChange={(e) => setProfile({ ...profile, emergencyContactPhone: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              placeholder="Relation"
              value={profile.emergencyContactRelation || ''}
              onChange={(e) => setProfile({ ...profile, emergencyContactRelation: e.target.value })}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <button type="submit" className="rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-bold text-white hover:bg-brand-700">
            Save Health Profile
          </button>
        </form>
      )}

      {checkoutPayment && (
        <CheckoutModal
          payment={checkoutPayment}
          onClose={() => setCheckoutPayment(null)}
          onSuccess={async () => {
            setCheckoutPayment(null);
            await loadAll();
            setBanner({ type: 'success', text: 'Payment confirmed! Video consultation room unlocked.' });
          }}
        />
      )}

      {activeRx && (
        <PrescriptionModal mode="view" prescription={activeRx} onClose={() => setActiveRx(null)} />
      )}

      {chatConsultation && (
        <ChatDrawer consultation={chatConsultation} onClose={() => setChatConsultation(null)} />
      )}
    </div>
  );
}
