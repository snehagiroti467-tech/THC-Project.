import React, { useState } from 'react';
import { CreditCard, ShieldCheck, Smartphone, X } from 'lucide-react';
import { billingApi, extractErrorMessage } from '../api/client';

export default function CheckoutModal({ payment, onClose, onSuccess }) {
  const [method, setMethod] = useState('CARD');
  const [cardNumber, setCardNumber] = useState('4532 1488 0343 6467');
  const [cardExpiry, setCardExpiry] = useState('08/29');
  const [cardCvv, setCardCvv] = useState('412');
  const [cardHolderName, setCardHolderName] = useState(payment?.patientName || '');
  const [upiId, setUpiId] = useState('patient@okaxis');
  const [simulateFailure, setSimulateFailure] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  if (!payment) return null;

  const handlePay = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setError('');
    try {
      const result = await billingApi.checkout(payment.id, {
        paymentMethod: method,
        cardNumber: method === 'CARD' ? cardNumber : null,
        cardExpiry: method === 'CARD' ? cardExpiry : null,
        cardCvv: method === 'CARD' ? cardCvv : null,
        cardHolderName: method === 'CARD' ? cardHolderName : null,
        upiId: method === 'UPI' ? upiId : null,
        simulateFailure,
      });
      onSuccess(result);
    } catch (err) {
      const resp = err?.response?.data;
      if (resp?.status === 'FAILED' && resp?.failureReason) {
        setError(`${resp.failureReason}. You may retry below.`);
      } else {
        setError(extractErrorMessage(err, 'Payment authorization failed.'));
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-lg rounded-2xl bg-white shadow-2xl border border-slate-200 overflow-hidden">
        <div className="flex items-center justify-between border-b border-slate-100 bg-slate-50 px-6 py-4">
          <div>
            <h3 className="text-lg font-bold text-slate-900">Sandbox Payment Checkout</h3>
            <p className="text-xs text-slate-500">Invoice {payment.invoiceNumber} • {payment.doctorName}</p>
          </div>
          <button onClick={onClose} className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-200 hover:text-slate-700">
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handlePay} className="space-y-4 p-6">
          <div className="rounded-xl bg-brand-50/70 p-4 text-sm border border-brand-100 space-y-1.5">
            <div className="flex justify-between text-slate-600">
              <span>Consultation Base Fee</span>
              <span>₹{payment.baseFee}</span>
            </div>
            <div className="flex justify-between text-slate-600">
              <span>Tax / GST</span>
              <span>₹{payment.taxAmount}</span>
            </div>
            <div className="flex justify-between text-slate-600">
              <span>Platform Service Charge</span>
              <span>₹{payment.serviceCharge}</span>
            </div>
            <div className="flex justify-between border-t border-brand-200 pt-2 text-base font-bold text-brand-900">
              <span>Total Payable</span>
              <span>₹{payment.totalAmount}</span>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <button
              type="button"
              onClick={() => setMethod('CARD')}
              className={`flex items-center justify-center gap-2 rounded-xl border px-3 py-2.5 text-sm font-semibold transition ${
                method === 'CARD'
                  ? 'border-brand-600 bg-brand-50 text-brand-700'
                  : 'border-slate-200 text-slate-600 hover:bg-slate-50'
              }`}
            >
              <CreditCard className="h-4 w-4" />
              Credit / Debit Card
            </button>
            <button
              type="button"
              onClick={() => setMethod('UPI')}
              className={`flex items-center justify-center gap-2 rounded-xl border px-3 py-2.5 text-sm font-semibold transition ${
                method === 'UPI'
                  ? 'border-brand-600 bg-brand-50 text-brand-700'
                  : 'border-slate-200 text-slate-600 hover:bg-slate-50'
              }`}
            >
              <Smartphone className="h-4 w-4" />
              UPI Instant Pay
            </button>
          </div>

          {method === 'CARD' ? (
            <div className="space-y-3">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Cardholder Name</label>
                <input
                  type="text"
                  value={cardHolderName}
                  onChange={(e) => setCardHolderName(e.target.value)}
                  required
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Card Number</label>
                <input
                  type="text"
                  value={cardNumber}
                  onChange={(e) => setCardNumber(e.target.value)}
                  required
                  placeholder="4532 1488 0343 6467"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">Expiry (MM/YY)</label>
                  <input
                    type="text"
                    value={cardExpiry}
                    onChange={(e) => setCardExpiry(e.target.value)}
                    required
                    placeholder="08/29"
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">CVV</label>
                  <input
                    type="password"
                    value={cardCvv}
                    onChange={(e) => setCardCvv(e.target.value)}
                    required
                    maxLength={4}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
                  />
                </div>
              </div>
            </div>
          ) : (
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">UPI ID / VPA</label>
              <input
                type="text"
                value={upiId}
                onChange={(e) => setUpiId(e.target.value)}
                required
                placeholder="name@okaxis"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
              />
            </div>
          )}

          <label className="flex items-center gap-2 text-xs text-slate-600 cursor-pointer">
            <input
              type="checkbox"
              checked={simulateFailure}
              onChange={(e) => setSimulateFailure(e.target.checked)}
              className="rounded border-slate-300 text-brand-600 focus:ring-brand-500"
            />
            Simulate declined payment (tests FR-5.2 failure handling)
          </label>

          {error && (
            <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs font-medium text-rose-700">
              {error}
            </div>
          )}

          <div className="flex items-center justify-between pt-2">
            <span className="inline-flex items-center gap-1 text-xs text-slate-500">
              <ShieldCheck className="h-4 w-4 text-brand-600" />
              Sandbox Encrypted
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={onClose}
                className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={submitting}
                className="rounded-lg bg-brand-600 px-5 py-2 text-sm font-semibold text-white shadow-sm hover:bg-brand-700 disabled:opacity-60"
              >
                {submitting ? 'Processing...' : `Pay ₹${payment.totalAmount}`}
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
}
