import React, { useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Client } from '@stomp/stompjs';
import {
  ArrowLeft,
  CheckCircle2,
  FileText,
  MessageSquare,
  Mic,
  MicOff,
  MonitorUp,
  PhoneOff,
  Play,
  Video,
  VideoOff,
} from 'lucide-react';
import { consultationApi, extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import StatusBadge from '../components/StatusBadge';
import ChatDrawer from '../components/ChatDrawer';
import PrescriptionModal from '../components/PrescriptionModal';

const ICE_SERVERS = [{ urls: 'stun:stun.l.google.com:19302' }];

export default function VideoRoomPage() {
  const { roomToken } = useParams();
  const navigate = useNavigate();
  const { user, token } = useAuth();

  const [consultation, setConsultation] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [statusMsg, setStatusMsg] = useState('Initializing secure room...');
  const [micEnabled, setMicEnabled] = useState(true);
  const [camEnabled, setCamEnabled] = useState(true);
  const [screenSharing, setScreenSharing] = useState(false);
  const [remoteConnected, setRemoteConnected] = useState(false);
  const [elapsedSeconds, setElapsedSeconds] = useState(0);
  const [clinicalNotes, setClinicalNotes] = useState('');
  const [showChat, setShowChat] = useState(false);
  const [showRxModal, setShowRxModal] = useState(false);

  const localVideoRef = useRef(null);
  const remoteVideoRef = useRef(null);
  const localStreamRef = useRef(null);
  const peerRef = useRef(null);
  const stompRef = useRef(null);

  useEffect(() => {
    let active = true;
    consultationApi
      .getByRoom(roomToken)
      .then((data) => {
        if (!active) return;
        setConsultation(data);
        setClinicalNotes(data.clinicalNotes || '');
        setStatusMsg(
          data.status === 'IN_PROGRESS'
            ? 'Consultation in progress — encrypted peer signaling active'
            : `Room ready (${data.status})`
        );
      })
      .catch((err) => {
        if (active) setError(extractErrorMessage(err, 'Unable to access this video consultation room.'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [roomToken]);

  useEffect(() => {
    if (consultation?.status !== 'IN_PROGRESS') return undefined;
    const base = consultation.startedAt
      ? Math.max(0, Math.floor((Date.now() - new Date(consultation.startedAt).getTime()) / 1000))
      : 0;
    setElapsedSeconds(base);
    const id = setInterval(() => setElapsedSeconds((s) => s + 1), 1000);
    return () => clearInterval(id);
  }, [consultation?.status, consultation?.startedAt]);

  useEffect(() => {
    if (!consultation || !token) return undefined;
    let disposed = false;

    const sendSignal = (type, payload = {}) => {
      if (stompRef.current?.connected) {
        stompRef.current.publish({
          destination: `/app/signal/${roomToken}`,
          body: JSON.stringify({ type, payload }),
        });
      }
    };

    const ensurePeer = () => {
      if (peerRef.current) return peerRef.current;
      const pc = new RTCPeerConnection({ iceServers: ICE_SERVERS });
      if (localStreamRef.current) {
        localStreamRef.current.getTracks().forEach((t) => pc.addTrack(t, localStreamRef.current));
      }
      pc.ontrack = (event) => {
        setRemoteConnected(true);
        if (remoteVideoRef.current && event.streams?.[0]) {
          remoteVideoRef.current.srcObject = event.streams[0];
        }
      };
      pc.onicecandidate = (event) => {
        if (event.candidate) {
          sendSignal('ICE_CANDIDATE', { candidate: event.candidate });
        }
      };
      pc.onconnectionstatechange = () => {
        if (pc.connectionState === 'connected') setRemoteConnected(true);
        if (pc.connectionState === 'disconnected' || pc.connectionState === 'closed') {
          setRemoteConnected(false);
        }
      };
      peerRef.current = pc;
      return pc;
    };

    const startMediaAndSignaling = async () => {
      if (navigator.mediaDevices?.getUserMedia) {
        try {
          const stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: true });
          if (disposed) {
            stream.getTracks().forEach((t) => t.stop());
            return;
          }
          localStreamRef.current = stream;
          if (localVideoRef.current) {
            localVideoRef.current.srcObject = stream;
          }
        } catch {
          setStatusMsg('Camera/mic unavailable in browser — signaling & chat remain active');
        }
      }

      const wsScheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
      const client = new Client({
        brokerURL: `${wsScheme}://${window.location.host}/ws`,
        connectHeaders: { Authorization: `Bearer ${token}` },
        reconnectDelay: 5000,
        onConnect: () => {
          client.subscribe(`/topic/room/${roomToken}`, async (frame) => {
            const msg = JSON.parse(frame.body);
            if (msg.senderUserId === user?.id) return;

            if (msg.type === 'JOIN') {
              setStatusMsg(`${msg.senderName} joined the room — negotiating WebRTC link...`);
              if (typeof RTCPeerConnection !== 'undefined') {
                const pc = ensurePeer();
                const offer = await pc.createOffer();
                await pc.setLocalDescription(offer);
                sendSignal('OFFER', { sdp: offer });
              }
            } else if (msg.type === 'OFFER' && msg.payload?.sdp && typeof RTCPeerConnection !== 'undefined') {
              const pc = ensurePeer();
              await pc.setRemoteDescription(new RTCSessionDescription(msg.payload.sdp));
              const answer = await pc.createAnswer();
              await pc.setLocalDescription(answer);
              sendSignal('ANSWER', { sdp: answer });
            } else if (msg.type === 'ANSWER' && msg.payload?.sdp && peerRef.current) {
              await peerRef.current.setRemoteDescription(new RTCSessionDescription(msg.payload.sdp));
            } else if (msg.type === 'ICE_CANDIDATE' && msg.payload?.candidate && peerRef.current) {
              try {
                await peerRef.current.addIceCandidate(new RTCIceCandidate(msg.payload.candidate));
              } catch {
                // Ignore late ICE candidates
              }
            } else if (msg.type === 'LEAVE') {
              setRemoteConnected(false);
              setStatusMsg(`${msg.senderName} left the video room.`);
            }
          });
          sendSignal('JOIN', { role: user?.role });
        },
      });
      stompRef.current = client;
      client.activate();
    };

    startMediaAndSignaling();

    return () => {
      disposed = true;
      sendSignal('LEAVE');
      stompRef.current?.deactivate();
      peerRef.current?.close();
      peerRef.current = null;
      localStreamRef.current?.getTracks().forEach((t) => t.stop());
    };
  }, [consultation?.id, roomToken, token, user?.id, user?.role]);

  const toggleMic = () => {
    const next = !micEnabled;
    localStreamRef.current?.getAudioTracks().forEach((t) => {
      t.enabled = next;
    });
    setMicEnabled(next);
  };

  const toggleCam = () => {
    const next = !camEnabled;
    localStreamRef.current?.getVideoTracks().forEach((t) => {
      t.enabled = next;
    });
    setCamEnabled(next);
  };

  const toggleScreenShare = async () => {
    if (!navigator.mediaDevices?.getDisplayMedia) {
      setStatusMsg('Screen sharing is not supported by this browser environment.');
      return;
    }
    if (!screenSharing) {
      try {
        const displayStream = await navigator.mediaDevices.getDisplayMedia({ video: true });
        const screenTrack = displayStream.getVideoTracks()[0];
        const sender = peerRef.current?.getSenders().find((s) => s.track?.kind === 'video');
        if (sender && screenTrack) {
          await sender.replaceTrack(screenTrack);
        }
        if (localVideoRef.current) localVideoRef.current.srcObject = displayStream;
        screenTrack.onended = () => setScreenSharing(false);
        setScreenSharing(true);
      } catch {
        setStatusMsg('Screen share cancelled.');
      }
    } else {
      const camTrack = localStreamRef.current?.getVideoTracks()[0];
      const sender = peerRef.current?.getSenders().find((s) => s.track?.kind === 'video');
      if (sender && camTrack) await sender.replaceTrack(camTrack);
      if (localVideoRef.current && localStreamRef.current) {
        localVideoRef.current.srcObject = localStreamRef.current;
      }
      setScreenSharing(false);
    }
  };

  const handleStart = async () => {
    try {
      const updated = await consultationApi.start(consultation.id);
      setConsultation(updated);
      setStatusMsg('Session started (IN_PROGRESS)');
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const handleComplete = async () => {
    try {
      const updated = await consultationApi.complete(consultation.id, clinicalNotes);
      setConsultation(updated);
      setStatusMsg(`Consultation completed (${updated.durationSeconds}s logged)`);
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const formatDuration = (sec) => {
    const m = String(Math.floor(sec / 60)).padStart(2, '0');
    const s = String(sec % 60).padStart(2, '0');
    return `${m}:${s}`;
  };

  if (loading) {
    return <div className="p-10 text-center text-slate-600">Connecting to encrypted room...</div>;
  }

  if (error && !consultation) {
    return (
      <div className="mx-auto max-w-lg px-4 py-12 text-center space-y-4">
        <div className="rounded-2xl border border-rose-200 bg-rose-50 p-6 text-rose-700 text-sm font-medium">{error}</div>
        <button onClick={() => navigate(-1)} className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white">
          Go Back
        </button>
      </div>
    );
  }

  return (
    <div className="min-h-[calc(100vh-64px)] bg-slate-950 text-white">
      <div className="mx-auto max-w-7xl px-4 py-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-slate-900 px-5 py-3.5 border border-slate-800">
          <div className="flex items-center gap-3">
            <button
              onClick={() => navigate(user?.role === 'DOCTOR' ? '/doctor' : '/patient')}
              className="rounded-lg bg-slate-800 p-2 text-slate-300 hover:bg-slate-700"
            >
              <ArrowLeft className="h-4 w-4" />
            </button>
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-base font-bold">
                  {consultation.doctorName} &harr; {consultation.patientName}
                </h1>
                <StatusBadge status={consultation.status} />
              </div>
              <p className="text-xs text-slate-400">
                Room <code className="text-teal-300">{consultation.roomToken}</code> • {statusMsg}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-3">
            {consultation.status === 'IN_PROGRESS' && (
              <span className="rounded-full bg-rose-500/20 px-3 py-1 text-xs font-bold text-rose-300 ring-1 ring-rose-500/40">
                LIVE • {formatDuration(elapsedSeconds)}
              </span>
            )}
            {consultation.status === 'COMPLETED' && (
              <span className="rounded-full bg-emerald-500/20 px-3 py-1 text-xs font-bold text-emerald-300">
                Duration: {formatDuration(consultation.durationSeconds)}
              </span>
            )}
            <button
              onClick={() => setShowChat(true)}
              className="inline-flex items-center gap-1.5 rounded-lg bg-slate-800 px-3 py-2 text-xs font-semibold text-slate-200 hover:bg-slate-700"
            >
              <MessageSquare className="h-4 w-4 text-teal-400" />
              Chat Drawer
            </button>
          </div>
        </div>

        {error && (
          <div className="rounded-xl bg-rose-950/70 border border-rose-700 px-4 py-2.5 text-xs text-rose-200">{error}</div>
        )}

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
          <div className="lg:col-span-2 space-y-4">
            <div className="relative aspect-video overflow-hidden rounded-2xl bg-slate-900 border border-slate-800 flex items-center justify-center">
              <video ref={remoteVideoRef} autoPlay playsInline className="h-full w-full object-cover" />
              {!remoteConnected && (
                <div className="absolute inset-0 flex flex-col items-center justify-center text-center p-6 bg-slate-900/90">
                  <div className="h-16 w-16 rounded-full bg-brand-600/20 border border-brand-500/40 flex items-center justify-center mb-3">
                    <Video className="h-7 w-7 text-teal-400" />
                  </div>
                  <p className="text-sm font-semibold text-slate-200">
                    Waiting for {user?.role === 'DOCTOR' ? consultation.patientName : consultation.doctorName} to join peer stream
                  </p>
                  <p className="text-xs text-slate-400 mt-1 max-w-md">
                    Both participants opening this room token in separate browser tabs establish a peer-to-peer WebRTC audio/video connection over WSS STOMP.
                  </p>
                </div>
              )}

              <div className="absolute bottom-4 right-4 h-32 w-48 overflow-hidden rounded-xl border-2 border-slate-700 bg-slate-950 shadow-xl">
                <video ref={localVideoRef} autoPlay muted playsInline className="h-full w-full object-cover" />
                <span className="absolute bottom-1 left-2 rounded bg-slate-900/80 px-1.5 py-0.5 text-[10px] font-semibold">
                  You ({user?.role})
                </span>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-center gap-3 rounded-2xl bg-slate-900 p-4 border border-slate-800">
              <button
                onClick={toggleMic}
                className={`inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold ${
                  micEnabled ? 'bg-slate-800 text-white hover:bg-slate-700' : 'bg-rose-600 text-white'
                }`}
              >
                {micEnabled ? <Mic className="h-4 w-4" /> : <MicOff className="h-4 w-4" />}
                {micEnabled ? 'Mute' : 'Unmuted Off'}
              </button>
              <button
                onClick={toggleCam}
                className={`inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold ${
                  camEnabled ? 'bg-slate-800 text-white hover:bg-slate-700' : 'bg-rose-600 text-white'
                }`}
              >
                {camEnabled ? <Video className="h-4 w-4" /> : <VideoOff className="h-4 w-4" />}
                {camEnabled ? 'Camera On' : 'Camera Off'}
              </button>
              <button
                onClick={toggleScreenShare}
                className={`inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold ${
                  screenSharing ? 'bg-brand-600 text-white' : 'bg-slate-800 text-white hover:bg-slate-700'
                }`}
              >
                <MonitorUp className="h-4 w-4" />
                {screenSharing ? 'Stop Share' : 'Share Screen'}
              </button>
              <button
                onClick={() => navigate(user?.role === 'DOCTOR' ? '/doctor' : '/patient')}
                className="inline-flex items-center gap-2 rounded-xl bg-rose-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-rose-700"
              >
                <PhoneOff className="h-4 w-4" />
                Leave Room
              </button>
            </div>
          </div>

          <div className="rounded-2xl bg-slate-900 border border-slate-800 p-5 space-y-4">
            <h2 className="text-sm font-bold uppercase tracking-wider text-teal-400">Consultation Lifecycle</h2>
            <div className="space-y-1 text-xs text-slate-300">
              <div><span className="text-slate-400">Appointment:</span> {consultation.appointmentCode}</div>
              <div><span className="text-slate-400">Specialty:</span> {consultation.doctorSpecialization}</div>
              <div><span className="text-slate-400">Reason:</span> {consultation.reasonForVisit}</div>
            </div>

            {consultation.status === 'SCHEDULED' && (
              <button
                onClick={handleStart}
                className="w-full inline-flex items-center justify-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-700"
              >
                <Play className="h-4 w-4" />
                Start Consultation Session
              </button>
            )}

            {user?.role === 'DOCTOR' && (
              <>
                <div>
                  <label className="block text-xs font-semibold text-slate-300 mb-1">Clinical Notes</label>
                  <textarea
                    rows={4}
                    value={clinicalNotes}
                    onChange={(e) => setClinicalNotes(e.target.value)}
                    placeholder="Record symptoms, observations, and follow-up plan..."
                    className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white focus:border-teal-500 focus:outline-none"
                  />
                </div>
                {consultation.status === 'IN_PROGRESS' && (
                  <button
                    onClick={handleComplete}
                    className="w-full inline-flex items-center justify-center gap-2 rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700"
                  >
                    <CheckCircle2 className="h-4 w-4" />
                    Complete & Log Duration
                  </button>
                )}
                <button
                  onClick={() => setShowRxModal(true)}
                  className="w-full inline-flex items-center justify-center gap-2 rounded-xl border border-teal-500/40 bg-teal-500/10 px-4 py-2.5 text-sm font-semibold text-teal-300 hover:bg-teal-500/20"
                >
                  <FileText className="h-4 w-4" />
                  Issue Digital Prescription
                </button>
              </>
            )}
          </div>
        </div>
      </div>

      {showChat && <ChatDrawer consultation={consultation} onClose={() => setShowChat(false)} />}
      {showRxModal && (
        <PrescriptionModal
          mode="create"
          appointment={{ id: consultation.appointmentId, patientName: consultation.patientName }}
          onClose={() => setShowRxModal(false)}
          onCreated={() => {
            setShowRxModal(false);
            setStatusMsg('Digital prescription issued and shared with patient.');
          }}
        />
      )}
    </div>
  );
}
