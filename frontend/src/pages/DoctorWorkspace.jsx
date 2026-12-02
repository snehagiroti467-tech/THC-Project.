import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  CalendarPlus,
  Clock,
  Download,
  FileText,
  MessageSquare,
  Stethoscope,
  Trash2,
  User,
  Video,
} from 'lucide-react';
import {
  appointmentApi,
  doctorApi,
  extractErrorMessage,
  patientApi,
  prescriptionApi,
} from '../api/client';
import StatusBadge from '../components/StatusBadge';
import PrescriptionModal from '../components/PrescriptionModal';
import ChatDrawer from '../components/ChatDrawer';

export default function DoctorWorkspace() {
  const navigate = useNavigate();
  const [tab, setTab] = useState('consultations');
  const [profile, setProfile] = useState(null);
  const [slots, setSlots] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [prescriptions, setPrescriptions] = useState([]);

  const [slotDate, setSlotDate] = useState('');
  const [startTime, setStartTime] = useState('10:00');
  const [endTime, setEndTime] = useState('10:30');

  const [patientRecord, setPatientRecord] = useState(null);
  const [rxTargetAppt, setRxTargetAppt] = useState(null);
  const [viewRx, setViewRx] = useState(null);
  const [chatConsultation, setChatConsultation] = useState(null);
  const [banner, setBanner] = useState({ type: '', text: '' });

  const loadAll = async () => {
    try {
      const [prof, mySlots, appts, rxs] = await Promise.all([
        doctorApi.getMyProfile(),
        doctorApi.getMySlots(),
        appointmentApi.listMine(),
        prescriptionApi.listMine(),
      ]);
      setProfile(prof);
      setSlots(mySlots);
      setAppointments(appts);
      setPrescriptions(rxs);
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err, 'Failed to load doctor workspace.') });
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleAddSlot = async (e) => {
    e.preventDefault();
    setBanner({ type: '', text: '' });
    try {
      await doctorApi.addSlot({ slotDate, startTime, endTime });
      setBanner({ type: 'success', text: `Slot published for ${slotDate} (${startTime}–${endTime}).` });
      await loadAll();
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  const handleDeleteSlot = async (slotId) => {
    try {
      await doctorApi.deleteSlot(slotId);
      await loadAll();
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    try {
      const updated = await doctorApi.updateMyProfile({
        fullName: profile.fullName,
        phone: profile.phone || '',
        specialization: profile.specialization,
        medicalLicenseId: profile.medicalLicenseId,
        consultationFee: Number(profile.consultationFee),
        yearsExperience: Number(profile.yearsExperience || 0),
        qualifications: profile.qualifications || '',
        bio: profile.bio || '',
      });
      setProfile(updated);
      setBanner({ type: 'success', text: 'Doctor profile & fee updated.' });
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  const openPatientHistory = async (patientId) => {
    try {
      const p = await patientApi.getById(patientId);
      setPatientRecord(p);
    } catch (err) {
      setBanner({ type: 'error', text: extractErrorMessage(err) });
    }
  };

  return (
    <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2.5">
            <h1 className="text-2xl font-bold text-slate-900">Doctor Workspace</h1>
            {profile && <StatusBadge status={profile.verificationStatus} />}
          </div>
          <p className="text-sm text-slate-600">
            Manage availability slots, conduct WebRTC video consultations, and issue digital prescriptions
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          {[
            { id: 'consultations', label: `Consultations (${appointments.length})`, icon: Video },
            { id: 'slots', label: `Availability Slots (${slots.length})`, icon: Clock },
            { id: 'prescriptions', label: `Prescriptions (${prescriptions.length})`, icon: FileText },
            { id: 'profile', label: 'Profile & Fee', icon: Stethoscope },
          ].map(({ id, label, icon: Icon }) => (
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

      {profile?.verificationStatus === 'PENDING' && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-xs font-medium text-amber-800">
          Your medical license is currently pending Admin verification. Update your profile and slots below so an Admin can verify your account for patient booking.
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

      {tab === 'consultations' && (
        <div className="space-y-3">
          {appointments.length === 0 && (
            <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
              No scheduled appointments yet.
            </div>
          )}
          {appointments.map((a) => (
            <div key={a.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-xs font-mono font-bold text-slate-500">{a.appointmentCode}</span>
                  <StatusBadge status={a.status} />
                  {a.consultationStatus && <StatusBadge status={a.consultationStatus} />}
                </div>
                <h3 className="text-base font-bold text-slate-900">{a.patientName}</h3>
                <p className="text-xs text-slate-600">
                  {new Date(a.scheduledStart).toLocaleString()} • {a.reasonForVisit}
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                <button
                  onClick={() => openPatientHistory(a.patientId)}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <User className="h-3.5 w-3.5" /> Patient History
                </button>
                {a.roomToken && a.status === 'CONFIRMED' && (
                  <button
                    onClick={() => navigate(`/room/${a.roomToken}`)}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-brand-600 px-3.5 py-2 text-xs font-bold text-white hover:bg-brand-700"
                  >
                    <Video className="h-3.5 w-3.5" /> Enter Video Room
                  </button>
                )}
                {a.consultationId && (
                  <>
                    <button
                      onClick={() =>
                        setChatConsultation({
                          id: a.consultationId,
                          appointmentCode: a.appointmentCode,
                          doctorName: a.doctorName,
                          patientName: a.patientName,
                        })
                      }
                      className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <MessageSquare className="h-3.5 w-3.5 text-brand-600" /> Chat
                    </button>
                    {a.status !== 'CANCELLED' && (
                      <button
                        onClick={() => setRxTargetAppt(a)}
                        className="inline-flex items-center gap-1 rounded-lg bg-slate-900 px-3 py-2 text-xs font-semibold text-white hover:bg-slate-800"
                      >
                        <FileText className="h-3.5 w-3.5" /> Issue Rx
                      </button>
                    )}
                  </>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      {tab === 'slots' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <form onSubmit={handleAddSlot} className="lg:col-span-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm space-y-4 h-fit">
            <div className="flex items-center gap-2 text-base font-bold text-slate-900">
              <CalendarPlus className="h-5 w-5 text-brand-600" />
              Publish Availability Slot
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Date *</label>
              <input
                type="date"
                required
                value={slotDate}
                onChange={(e) => setSlotDate(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Start Time *</label>
                <input
                  type="time"
                  required
                  value={startTime}
                  onChange={(e) => setStartTime(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">End Time *</label>
                <input
                  type="time"
                  required
                  value={endTime}
                  onChange={(e) => setEndTime(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            </div>
            <button type="submit" className="w-full rounded-xl bg-brand-600 py-2.5 text-sm font-bold text-white hover:bg-brand-700">
              Add Time Slot
            </button>
          </form>

          <div className="lg:col-span-8 grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3 h-fit">
            {slots.map((s) => (
              <div key={s.id} className="flex items-center justify-between rounded-xl border border-slate-200 bg-white p-3.5 shadow-sm">
                <div>
                  <div className="text-xs font-bold text-slate-900">{s.slotDate}</div>
                  <div className="text-xs text-slate-600">{s.startTime.slice(0, 5)} – {s.endTime.slice(0, 5)}</div>
                  <span className={`text-[10px] font-bold ${s.available ? 'text-emerald-600' : 'text-amber-600'}`}>
                    {s.available ? 'OPEN' : 'RESERVED'}
                  </span>
                </div>
                {s.available && (
                  <button
                    onClick={() => handleDeleteSlot(s.id)}
                    aria-label="Delete slot"
                    className="rounded-lg p-1.5 text-rose-600 hover:bg-rose-50"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {tab === 'prescriptions' && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {prescriptions.map((rx) => (
            <div key={rx.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm space-y-2">
              <div className="flex items-start justify-between">
                <div>
                  <span className="text-xs font-mono font-bold text-brand-700">{rx.prescriptionNumber}</span>
                  <h3 className="text-base font-bold text-slate-900">Patient: {rx.patientName}</h3>
                </div>
                <div className="flex gap-2">
                  <button onClick={() => setViewRx(rx)} className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-semibold">
                    View
                  </button>
                  <button
                    onClick={() => prescriptionApi.downloadPdf(rx.id, rx.prescriptionNumber)}
                    className="inline-flex items-center gap-1 rounded-lg bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white"
                  >
                    <Download className="h-3.5 w-3.5" /> PDF
                  </button>
                </div>
              </div>
              <p className="text-xs text-slate-600">{rx.diagnosisNotes}</p>
            </div>
          ))}
        </div>
      )}

      {tab === 'profile' && profile && (
        <form onSubmit={handleSaveProfile} className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4 max-w-2xl">
          <h2 className="text-lg font-bold text-slate-900">Doctor Profile &amp; Consultation Fee</h2>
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
              <label className="block text-xs font-semibold text-slate-700 mb-1">Specialization</label>
              <input
                required
                value={profile.specialization || ''}
                onChange={(e) => setProfile({ ...profile, specialization: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Medical License ID</label>
              <input
                required
                value={profile.medicalLicenseId || ''}
                onChange={(e) => setProfile({ ...profile, medicalLicenseId: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Consultation Fee (INR)</label>
              <input
                type="number"
                min="1"
                required
                value={profile.consultationFee || ''}
                onChange={(e) => setProfile({ ...profile, consultationFee: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Years Experience</label>
              <input
                type="number"
                min="0"
                value={profile.yearsExperience || 0}
                onChange={(e) => setProfile({ ...profile, yearsExperience: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Qualifications</label>
              <input
                value={profile.qualifications || ''}
                onChange={(e) => setProfile({ ...profile, qualifications: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Clinical Bio</label>
            <textarea
              rows={3}
              value={profile.bio || ''}
              onChange={(e) => setProfile({ ...profile, bio: e.target.value })}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <button type="submit" className="rounded-xl bg-brand-600 px-5 py-2.5 text-sm font-bold text-white hover:bg-brand-700">
            Update Doctor Profile
          </button>
        </form>
      )}

      {patientRecord && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-lg rounded-2xl bg-white p-6 shadow-2xl space-y-3">
            <div className="flex items-center justify-between border-b pb-3">
              <h3 className="text-lg font-bold text-slate-900">Patient Health History — {patientRecord.fullName}</h3>
              <button onClick={() => setPatientRecord(null)} className="text-sm font-semibold text-slate-500">Close</button>
            </div>
            <div className="grid grid-cols-2 gap-2 text-xs">
              <div><strong>Blood Group:</strong> {patientRecord.bloodGroup || '-'}</div>
              <div><strong>Gender:</strong> {patientRecord.gender || '-'}</div>
              <div><strong>DOB:</strong> {patientRecord.dateOfBirth || '-'}</div>
              <div><strong>Phone:</strong> {patientRecord.phone || '-'}</div>
            </div>
            <div className="text-xs"><strong>Allergies:</strong> {patientRecord.allergies || 'None reported'}</div>
            <div className="text-xs"><strong>Medical History:</strong> {patientRecord.medicalHistory || 'None reported'}</div>
            <div className="text-xs">
              <strong>Emergency Contact:</strong> {patientRecord.emergencyContactName || '-'} ({patientRecord.emergencyContactPhone || '-'})
            </div>
          </div>
        </div>
      )}

      {rxTargetAppt && (
        <PrescriptionModal
          mode="create"
          appointment={rxTargetAppt}
          onClose={() => setRxTargetAppt(null)}
          onCreated={async () => {
            setRxTargetAppt(null);
            await loadAll();
            setBanner({ type: 'success', text: 'Digital prescription issued and available as PDF.' });
          }}
        />
      )}

      {viewRx && <PrescriptionModal mode="view" prescription={viewRx} onClose={() => setViewRx(null)} />}
      {chatConsultation && <ChatDrawer consultation={chatConsultation} onClose={() => setChatConsultation(null)} />}
    </div>
  );
}
