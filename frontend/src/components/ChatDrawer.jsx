import React, { useEffect, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { Check, CheckCheck, Paperclip, Send, X } from 'lucide-react';
import { extractErrorMessage, messageApi } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function ChatDrawer({ consultation, onClose }) {
  const { user, token } = useAuth();
  const [messages, setMessages] = useState([]);
  const [body, setBody] = useState('');
  const [file, setFile] = useState(null);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const endRef = useRef(null);

  useEffect(() => {
    if (!consultation?.id) return;
    let active = true;

    const load = async () => {
      try {
        const list = await messageApi.getThread(consultation.id);
        if (!active) return;
        setMessages(list);
        await messageApi.markRead(consultation.id);
      } catch (err) {
        if (active) setError(extractErrorMessage(err, 'Failed to load messages.'));
      }
    };
    load();

    const wsScheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
    const brokerURL = `${wsScheme}://${window.location.host}/ws`;
    const client = new Client({
      brokerURL,
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 5000,
      onConnect: () => {
        client.subscribe(`/topic/chat/${consultation.id}`, (frame) => {
          const payload = JSON.parse(frame.body);
          if (payload.event === 'READ_RECEIPT') {
            setMessages((prev) =>
              prev.map((m) =>
                m.receiverUserId === payload.readerUserId ? { ...m, read: true, readAt: payload.readAt } : m
              )
            );
          } else {
            setMessages((prev) => (prev.some((m) => m.id === payload.id) ? prev : [...prev, payload]));
            if (payload.receiverUserId === user?.id) {
              messageApi.markRead(consultation.id).catch(() => {});
            }
          }
        });
      },
    });
    client.activate();

    return () => {
      active = false;
      client.deactivate();
    };
  }, [consultation?.id, token, user?.id]);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  if (!consultation) return null;

  const handleSend = async (e) => {
    e.preventDefault();
    if (!body.trim() && !file) return;
    setSending(true);
    setError('');
    try {
      const created = file
        ? await messageApi.sendWithAttachment(consultation.id, body, file)
        : await messageApi.sendText(consultation.id, body);
      setMessages((prev) => (prev.some((m) => m.id === created.id) ? prev : [...prev, created]));
      setBody('');
      setFile(null);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to send message.'));
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-slate-900/40">
      <div className="flex h-full w-full max-w-md flex-col bg-white shadow-2xl border-l border-slate-200">
        <div className="flex items-center justify-between border-b border-slate-200 bg-brand-700 px-5 py-4 text-white">
          <div>
            <h3 className="text-base font-bold">Secure Consultation Chat</h3>
            <p className="text-xs text-brand-100">
              {consultation.appointmentCode} • {user?.role === 'DOCTOR' ? consultation.patientName : consultation.doctorName}
            </p>
          </div>
          <button onClick={onClose} className="rounded-lg p-1 text-brand-100 hover:bg-brand-600">
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="flex-1 space-y-3 overflow-y-auto bg-slate-50 p-4">
          {messages.length === 0 && (
            <p className="py-12 text-center text-xs text-slate-500">
              No messages yet. Share symptoms, reports, or follow-up instructions here.
            </p>
          )}
          {messages.map((m) => {
            const mine = m.senderUserId === user?.id;
            return (
              <div key={m.id} className={`flex flex-col ${mine ? 'items-end' : 'items-start'}`}>
                <div
                  className={`max-w-[85%] rounded-2xl px-3.5 py-2.5 text-sm shadow-sm ${
                    mine ? 'bg-brand-600 text-white' : 'bg-white text-slate-800 border border-slate-200'
                  }`}
                >
                  <div className={`mb-0.5 text-[11px] font-semibold ${mine ? 'text-brand-100' : 'text-slate-500'}`}>
                    {m.senderName} ({m.senderRole})
                  </div>
                  <p className="whitespace-pre-wrap">{m.body}</p>
                  {m.hasAttachment && (
                    <button
                      type="button"
                      onClick={() => messageApi.downloadAttachment(m.id, m.attachmentName)}
                      className={`mt-2 inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1 text-xs font-semibold ${
                        mine ? 'bg-brand-700 text-white hover:bg-brand-900' : 'bg-slate-100 text-brand-700 hover:bg-slate-200'
                      }`}
                    >
                      <Paperclip className="h-3.5 w-3.5" />
                      {m.attachmentName}
                    </button>
                  )}
                </div>
                <div className="mt-1 flex items-center gap-1 text-[10px] text-slate-400">
                  <span>{new Date(m.sentAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</span>
                  {mine && (m.read ? <CheckCheck className="h-3.5 w-3.5 text-brand-600" /> : <Check className="h-3.5 w-3.5" />)}
                </div>
              </div>
            );
          })}
          <div ref={endRef} />
        </div>

        <form onSubmit={handleSend} className="border-t border-slate-200 bg-white p-3 space-y-2">
          {error && <div className="text-xs text-rose-600">{error}</div>}
          {file && (
            <div className="flex items-center justify-between rounded-lg bg-brand-50 px-3 py-1.5 text-xs text-brand-800">
              <span className="truncate">{file.name}</span>
              <button type="button" onClick={() => setFile(null)} className="text-rose-600 font-semibold ml-2">
                Remove
              </button>
            </div>
          )}
          <div className="flex items-center gap-2">
            <label className="cursor-pointer rounded-lg border border-slate-200 p-2 text-slate-600 hover:bg-slate-50" title="Attach lab report or image">
              <Paperclip className="h-4 w-4" />
              <input
                type="file"
                className="hidden"
                accept=".pdf,.png,.jpg,.jpeg,.webp,.txt"
                onChange={(e) => setFile(e.target.files?.[0] || null)}
              />
            </label>
            <input
              type="text"
              value={body}
              onChange={(e) => setBody(e.target.value)}
              placeholder="Write a secure message..."
              className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none"
            />
            <button
              type="submit"
              disabled={sending}
              className="rounded-lg bg-brand-600 p-2.5 text-white hover:bg-brand-700 disabled:opacity-60"
            >
              <Send className="h-4 w-4" />
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
