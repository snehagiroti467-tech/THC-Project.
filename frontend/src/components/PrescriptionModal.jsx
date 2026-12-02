import React, { useState } from 'react';
import { Download, FileText, Plus, Printer, Trash2, X } from 'lucide-react';
import { extractErrorMessage, prescriptionApi } from '../api/client';

export default function PrescriptionModal({ mode, appointment, prescription, onClose, onCreated }) {
  const [diagnosisNotes, setDiagnosisNotes] = useState('');
  const [advice, setAdvice] = useState('');
  const [validUntil, setValidUntil] = useState('');
  const [medications, setMedications] = useState([
    { drugName: '', dosage: '', frequency: '', duration: '', instructions: '' },
  ]);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  if (!appointment && !prescription) return null;

  const updateMed = (index, field, value) => {
    setMedications((prev) => prev.map((m, i) => (i === index ? { ...m, [field]: value } : m)));
  };

  const addMedRow = () => {
    setMedications((prev) => [...prev, { drugName: '', dosage: '', frequency: '', duration: '', instructions: '' }]);
  };

  const removeMedRow = (index) => {
    setMedications((prev) => (prev.length > 1 ? prev.filter((_, i) => i !== index) : prev));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setError('');
    try {
      const created = await prescriptionApi.create({
        appointmentId: appointment.id,
        diagnosisNotes,
        advice: advice || null,
        validUntil: validUntil || null,
        medications,
      });
      onCreated(created);
    } catch (err) {
      setError(extractErrorMessage(err, 'Unable to issue prescription.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 overflow-y-auto">
      <div className="my-8 w-full max-w-2xl rounded-2xl bg-white shadow-2xl border border-slate-200 overflow-hidden">
        <div className="flex items-center justify-between border-b border-slate-100 bg-slate-50 px-6 py-4 no-print">
          <div className="flex items-center gap-2">
            <FileText className="h-5 w-5 text-brand-600" />
            <h3 className="text-lg font-bold text-slate-900">
              {mode === 'create'
                ? `Issue Digital Prescription — ${appointment.patientName}`
                : `Digital Prescription ${prescription.prescriptionNumber}`}
            </h3>
          </div>
          <button onClick={onClose} className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-200">
            <X className="h-5 w-5" />
          </button>
        </div>

        {mode === 'create' ? (
          <form onSubmit={handleSubmit} className="space-y-4 p-6">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Diagnosis Notes *</label>
              <textarea
                rows={3}
                required
                value={diagnosisNotes}
                onChange={(e) => setDiagnosisNotes(e.target.value)}
                placeholder="Primary assessment, clinical observations..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <label className="text-xs font-semibold text-slate-700">Medications *</label>
                <button
                  type="button"
                  onClick={addMedRow}
                  className="inline-flex items-center gap-1 rounded-lg bg-brand-50 px-2.5 py-1 text-xs font-semibold text-brand-700 hover:bg-brand-100"
                >
                  <Plus className="h-3.5 w-3.5" /> Add Medication
                </button>
              </div>
              {medications.map((med, idx) => (
                <div key={idx} className="grid grid-cols-1 sm:grid-cols-12 gap-2 rounded-xl border border-slate-200 bg-slate-50/70 p-3">
                  <input
                    required
                    placeholder="Drug name"
                    value={med.drugName}
                    onChange={(e) => updateMed(idx, 'drugName', e.target.value)}
                    className="sm:col-span-3 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs"
                  />
                  <input
                    required
                    placeholder="Dosage (500mg)"
                    value={med.dosage}
                    onChange={(e) => updateMed(idx, 'dosage', e.target.value)}
                    className="sm:col-span-2 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs"
                  />
                  <input
                    required
                    placeholder="Freq (1-0-1)"
                    value={med.frequency}
                    onChange={(e) => updateMed(idx, 'frequency', e.target.value)}
                    className="sm:col-span-2 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs"
                  />
                  <input
                    required
                    placeholder="Duration (5 days)"
                    value={med.duration}
                    onChange={(e) => updateMed(idx, 'duration', e.target.value)}
                    className="sm:col-span-2 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs"
                  />
                  <input
                    placeholder="After food..."
                    value={med.instructions}
                    onChange={(e) => updateMed(idx, 'instructions', e.target.value)}
                    className="sm:col-span-2 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs"
                  />
                  <button
                    type="button"
                    onClick={() => removeMedRow(idx)}
                    aria-label="Remove medication"
                    className="sm:col-span-1 flex items-center justify-center rounded-lg text-rose-600 hover:bg-rose-50 p-1"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              ))}
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Clinical Advice / Follow-up</label>
                <input
                  type="text"
                  value={advice}
                  onChange={(e) => setAdvice(e.target.value)}
                  placeholder="Hydration, rest, follow-up in 7 days"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Valid Until</label>
                <input
                  type="date"
                  value={validUntil}
                  onChange={(e) => setValidUntil(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            </div>

            {error && (
              <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs font-medium text-rose-700">
                {error}
              </div>
            )}

            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={onClose} className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700">
                Cancel
              </button>
              <button type="submit" disabled={submitting} className="rounded-lg bg-brand-600 px-5 py-2 text-sm font-semibold text-white hover:bg-brand-700 disabled:opacity-60">
                {submitting ? 'Issuing...' : 'Issue Prescription'}
              </button>
            </div>
          </form>
        ) : (
          <div className="space-y-4 p-6">
            <div className="grid grid-cols-2 gap-4 rounded-xl bg-slate-50 p-4 text-sm border border-slate-200">
              <div>
                <div className="text-xs text-slate-500">Doctor</div>
                <div className="font-semibold text-slate-900">{prescription.doctorName}</div>
                <div className="text-xs text-slate-600">{prescription.doctorSpecialization} • {prescription.medicalLicenseId}</div>
              </div>
              <div>
                <div className="text-xs text-slate-500">Patient</div>
                <div className="font-semibold text-slate-900">{prescription.patientName}</div>
                <div className="text-xs text-slate-600">Appt {prescription.appointmentCode} • Valid until {prescription.validUntil || 'As directed'}</div>
              </div>
            </div>

            <div>
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500 mb-1">Diagnosis</h4>
              <p className="text-sm text-slate-800 whitespace-pre-wrap">{prescription.diagnosisNotes}</p>
            </div>

            <div>
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500 mb-2">Medications</h4>
              <div className="overflow-x-auto rounded-xl border border-slate-200">
                <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
                  <thead className="bg-brand-700 text-white">
                    <tr>
                      <th className="px-3 py-2">Drug</th>
                      <th className="px-3 py-2">Dosage</th>
                      <th className="px-3 py-2">Frequency</th>
                      <th className="px-3 py-2">Duration</th>
                      <th className="px-3 py-2">Instructions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 bg-white">
                    {prescription.medications.map((m, idx) => (
                      <tr key={idx}>
                        <td className="px-3 py-2 font-semibold text-slate-900">{m.drugName}</td>
                        <td className="px-3 py-2">{m.dosage}</td>
                        <td className="px-3 py-2">{m.frequency}</td>
                        <td className="px-3 py-2">{m.duration}</td>
                        <td className="px-3 py-2 text-slate-600">{m.instructions || '-'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            {prescription.advice && (
              <div>
                <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500 mb-1">Advice</h4>
                <p className="text-sm text-slate-700">{prescription.advice}</p>
              </div>
            )}

            <div className="flex flex-wrap justify-end gap-2 pt-2 no-print">
              <button
                type="button"
                onClick={() => window.print()}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
              >
                <Printer className="h-4 w-4" /> Print
              </button>
              <button
                type="button"
                onClick={() => prescriptionApi.downloadPdf(prescription.id, prescription.prescriptionNumber)}
                className="inline-flex items-center gap-1.5 rounded-lg bg-brand-600 px-4 py-2 text-sm font-semibold text-white hover:bg-brand-700"
              >
                <Download className="h-4 w-4" /> Download PDF
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
