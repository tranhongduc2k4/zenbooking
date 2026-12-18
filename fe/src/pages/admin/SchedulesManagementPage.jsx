import React, { useState, useEffect, useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  CalendarClock,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  Plus,
  RefreshCw,
  CheckCircle2,
  XCircle,
  AlertTriangle,
  ShieldAlert,
  Clock,
  Save,
  Trash2,
  Stethoscope,
  Check,
  X
} from 'lucide-react';
import scheduleApi from '../../services/scheduleApi';
import { doctorApi } from '../../services/doctorApi';

const DAYS_OF_WEEK = [
  { key: 'MONDAY', label: 'Thứ 2', short: 'T2' },
  { key: 'TUESDAY', label: 'Thứ 3', short: 'T3' },
  { key: 'WEDNESDAY', label: 'Thứ 4', short: 'T4' },
  { key: 'THURSDAY', label: 'Thứ 5', short: 'T5' },
  { key: 'FRIDAY', label: 'Thứ 6', short: 'T6' },
  { key: 'SATURDAY', label: 'Thứ 7', short: 'T7' },
  { key: 'SUNDAY', label: 'Chủ nhật', short: 'CN' },
];

const SHIFTS = [
  { key: 'MORNING', label: 'Ca Sáng', time: '08:00 - 12:00', badgeClass: 'bg-sky-50 text-sky-700 border-sky-200' },
  { key: 'AFTERNOON', label: 'Ca Chiều', time: '13:30 - 17:30', badgeClass: 'bg-indigo-50 text-indigo-700 border-indigo-200' },
  { key: 'EVENING', label: 'Ca Tối / Trực', time: '18:00 - 20:30', badgeClass: 'bg-purple-50 text-purple-700 border-purple-200' },
];

const toLocalISO = (date) => {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
};

const formatShortVN = (isoStr) => {
  if (!isoStr) return '';
  const [, m, d] = isoStr.split('-');
  return `${d}/${m}`;
};

const getMondayOfWeek = (date) => {
  const d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  const day = d.getDay();
  const diff = d.getDate() - day + (day === 0 ? -6 : 1);
  d.setDate(diff);
  return d;
};

const addDays = (date, days) => {
  const d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  d.setDate(d.getDate() + days);
  return d;
};

const SchedulesManagementPage = () => {
  const [searchParams] = useSearchParams();
  const doctorIdParam = searchParams.get('doctorId');

  const userRole = localStorage.getItem('user_role') || '';
  const storedUser = useMemo(() => {
    try {
      return JSON.parse(localStorage.getItem('user') || '{}');
    } catch {
      return {};
    }
  }, []);

  const isAdmin = userRole === 'ROLE_ADMIN' || userRole === 'ADMIN';
  const isDoctor = userRole === 'ROLE_DOCTOR' || userRole === 'DOCTOR';

  // Tabs: ROSTER | WEEKLY | OVERRIDES
  const [activeTab, setActiveTab] = useState(doctorIdParam && isAdmin ? 'WEEKLY' : 'ROSTER');

  // Feedback / Conflict banner
  const [feedback, setFeedback] = useState(null);
  const [conflictAlert, setConflictAlert] = useState('');

  // Shared doctors list (Admin)
  const [doctors, setDoctors] = useState([]);
  const [selectedDoctorId, setSelectedDoctorId] = useState(doctorIdParam || '');

  // Tab 1: Roster (Weekly view for Admin, 14-day view for Doctor)
  const [weekStart, setWeekStart] = useState(() => getMondayOfWeek(new Date()));
  const [rosterData, setRosterData] = useState([]);
  const [loadingRoster, setLoadingRoster] = useState(false);

  // Tab 2: Weekly template matrix
  const [weeklyMatrix, setWeeklyMatrix] = useState({}); // key: `${day}_${shift}` -> { active, onCall, note }
  const [loadingWeekly, setLoadingWeekly] = useState(false);
  const [savingWeekly, setSavingWeekly] = useState(false);

  // Tab 3: Overrides / Leave & Duty Requests
  const [overrides, setOverrides] = useState([]);
  const [overrideFilter, setOverrideFilter] = useState(isAdmin ? 'PENDING' : 'ALL');
  const [loadingOverrides, setLoadingOverrides] = useState(false);

  // Modal: Create Override / Duty / Leave Request
  const [showOverrideModal, setShowOverrideModal] = useState(false);
  const [overrideForm, setOverrideForm] = useState({
    doctorId: '',
    workDate: toLocalISO(new Date()),
    shiftType: 'EVENING',
    overrideType: isAdmin ? 'ON_CALL_DUTY' : 'DAY_OFF',
    reason: '',
  });
  const [submittingOverride, setSubmittingOverride] = useState(false);

  // Review Modal (Admin)
  const [reviewingItem, setReviewingItem] = useState(null);
  const [reviewStatus, setReviewStatus] = useState('APPROVED');
  const [reviewNote, setReviewNote] = useState('');
  const [submittingReview, setSubmittingReview] = useState(false);

  const showToast = (type, text) => {
    setFeedback({ type, text });
    setTimeout(() => setFeedback(null), 5000);
  };

  // Load doctors for Admin
  useEffect(() => {
    if (!isAdmin) return;
    doctorApi.getAllDoctors()
      .then((res) => {
        const list = Array.isArray(res) ? res : (res?.data || []);
        setDoctors(list);
        if (list.length > 0 && !selectedDoctorId) {
          setSelectedDoctorId(String(doctorIdParam || list[0].id));
        }
        if (list.length > 0) {
          setOverrideForm((prev) => ({ ...prev, doctorId: prev.doctorId || String(list[0].id) }));
        }
      })
      .catch((err) => console.error('Lỗi tải danh sách bác sĩ:', err));
  }, [isAdmin, doctorIdParam]);

  // Load Roster (Tab 1)
  const fetchRoster = async () => {
    try {
      setLoadingRoster(true);
      const start = isDoctor ? new Date() : weekStart;
      const end = isDoctor ? addDays(new Date(), 13) : addDays(weekStart, 6);
      const docFilter = isDoctor ? storedUser?.id : null;
      const res = await scheduleApi.getRoster(toLocalISO(start), toLocalISO(end), docFilter);
      const list = Array.isArray(res) ? res : (res?.data || []);
      setRosterData(list);
    } catch (err) {
      console.error('Lỗi tải bảng lịch trực:', err);
      showToast('error', 'Không thể tải bảng lịch trực.');
    } finally {
      setLoadingRoster(false);
    }
  };

  useEffect(() => {
    if (activeTab === 'ROSTER') {
      fetchRoster();
    }
  }, [activeTab, weekStart]);

  // Load Weekly Matrix (Tab 2)
  const fetchWeeklyForDoctor = async (docId) => {
    if (!docId && isAdmin) return;
    try {
      setLoadingWeekly(true);
      setConflictAlert('');
      const res = await scheduleApi.getWeeklySchedules(isAdmin ? Number(docId) : undefined);
      const list = Array.isArray(res) ? res : (res?.data || []);
      const docSchedule = list[0];
      const map = {};
      if (docSchedule && Array.isArray(docSchedule.shifts)) {
        docSchedule.shifts.forEach((s) => {
          map[`${s.dayOfWeek}_${s.shiftType}`] = {
            active: Boolean(s.active),
            onCall: Boolean(s.onCall),
            note: s.note || '',
          };
        });
      }
      setWeeklyMatrix(map);
    } catch (err) {
      console.error('Lỗi tải lịch cố định:', err);
      showToast('error', 'Không thể tải cấu hình ca làm cố định.');
    } finally {
      setLoadingWeekly(false);
    }
  };

  useEffect(() => {
    if (activeTab === 'WEEKLY' && (isDoctor || selectedDoctorId)) {
      fetchWeeklyForDoctor(selectedDoctorId);
    }
  }, [activeTab, selectedDoctorId]);

  // Load Overrides (Tab 3)
  const fetchOverrides = async () => {
    try {
      setLoadingOverrides(true);
      const params = overrideFilter !== 'ALL' ? { status: overrideFilter } : {};
      const res = await scheduleApi.getOverrides(params);
      const list = Array.isArray(res) ? res : (res?.data || []);
      setOverrides(list);
    } catch (err) {
      console.error('Lỗi tải danh sách đơn đổi ca/nghỉ:', err);
      showToast('error', 'Không thể tải danh sách yêu cầu.');
    } finally {
      setLoadingOverrides(false);
    }
  };

  useEffect(() => {
    fetchOverrides();
  }, [overrideFilter]);

  const pendingCount = useMemo(() => {
    if (overrideFilter === 'PENDING') return overrides.length;
    return overrides.filter((o) => o.status === 'PENDING').length;
  }, [overrides, overrideFilter]);

  // Toggle shift cell in weekly matrix
  const toggleShiftCell = (dayKey, shiftKey) => {
    if (!isAdmin) return;
    const k = `${dayKey}_${shiftKey}`;
    setWeeklyMatrix((prev) => {
      const curr = prev[k];
      if (curr?.active) {
        const copy = { ...prev };
        delete copy[k];
        return copy;
      }
      return {
        ...prev,
        [k]: { active: true, onCall: shiftKey === 'EVENING', note: '' },
      };
    });
  };

  const toggleOnCallCell = (e, dayKey, shiftKey) => {
    e.stopPropagation();
    if (!isAdmin) return;
    const k = `${dayKey}_${shiftKey}`;
    setWeeklyMatrix((prev) => {
      const curr = prev[k];
      if (!curr?.active) return prev;
      return {
        ...prev,
        [k]: { ...curr, onCall: !curr.onCall },
      };
    });
  };

  const handleSaveWeekly = async () => {
    if (!selectedDoctorId) return;
    try {
      setSavingWeekly(true);
      setConflictAlert('');
      const shiftsPayload = [];
      DAYS_OF_WEEK.forEach((d) => {
        SHIFTS.forEach((s) => {
          const item = weeklyMatrix[`${d.key}_${s.key}`];
          if (item?.active) {
            shiftsPayload.push({
              dayOfWeek: d.key,
              shiftType: s.key,
              onCall: Boolean(item.onCall),
              active: true,
              note: item.note || null,
            });
          }
        });
      });

      await scheduleApi.saveWeeklySchedule(Number(selectedDoctorId), shiftsPayload);
      showToast('success', 'Đã lưu cấu hình ca làm cố định thành công!');
      fetchRoster();
    } catch (err) {
      const msg = err.response?.data?.message || 'Không thể lưu lịch cố định.';
      if (err.response?.status === 409) {
        setConflictAlert(msg);
      }
      showToast('error', msg);
    } finally {
      setSavingWeekly(false);
    }
  };

  const handleCreateOverride = async (e) => {
    e.preventDefault();
    try {
      setSubmittingOverride(true);
      setConflictAlert('');
      const payload = {
        doctorId: isAdmin ? Number(overrideForm.doctorId) : null,
        workDate: overrideForm.workDate,
        shiftType: overrideForm.overrideType === 'DAY_OFF' && overrideForm.shiftType === 'FULL_DAY'
          ? null
          : overrideForm.shiftType,
        overrideType: overrideForm.overrideType,
        reason: overrideForm.reason?.trim() || null,
      };
      await scheduleApi.createOverride(payload);
      showToast(
        'success',
        isAdmin
          ? 'Đã phân công lịch trực / thay đổi ca thành công!'
          : 'Đã gửi yêu cầu tới Quản trị viên chờ duyệt!'
      );
      setShowOverrideModal(false);
      setOverrideForm((prev) => ({ ...prev, reason: '' }));
      fetchOverrides();
      if (activeTab === 'ROSTER') fetchRoster();
    } catch (err) {
      const msg = err.response?.data?.message || 'Không thể tạo yêu cầu thay đổi lịch.';
      if (err.response?.status === 409) {
        setConflictAlert(msg);
      }
      showToast('error', msg);
    } finally {
      setSubmittingOverride(false);
    }
  };

  const handleConfirmReview = async () => {
    if (!reviewingItem) return;
    try {
      setSubmittingReview(true);
      setConflictAlert('');
      await scheduleApi.reviewOverride(reviewingItem.id, reviewStatus, reviewNote.trim());
      showToast(
        'success',
        reviewStatus === 'APPROVED'
          ? `Đã duyệt yêu cầu của ${reviewingItem.doctorName}!`
          : `Đã từ chối yêu cầu của ${reviewingItem.doctorName}.`
      );
      setReviewingItem(null);
      setReviewNote('');
      fetchOverrides();
      if (activeTab === 'ROSTER') fetchRoster();
    } catch (err) {
      const msg = err.response?.data?.message || 'Không thể duyệt yêu cầu.';
      if (err.response?.status === 409) {
        setConflictAlert(msg);
        setReviewingItem(null);
      }
      showToast('error', msg);
    } finally {
      setSubmittingReview(false);
    }
  };

  const handleDeleteOverride = async (id) => {
    try {
      await scheduleApi.deleteOverride(id);
      showToast('success', 'Đã hủy yêu cầu lịch làm việc.');
      fetchOverrides();
      if (activeTab === 'ROSTER') fetchRoster();
    } catch (err) {
      showToast('error', err.response?.data?.message || 'Không thể xóa yêu cầu.');
    }
  };

  // Group roster by doctor (for Admin week grid)
  const weekDays = useMemo(() => {
    return Array.from({ length: 7 }, (_, i) => {
      const d = addDays(weekStart, i);
      return {
        iso: toLocalISO(d),
        label: DAYS_OF_WEEK[i].short,
        fullLabel: DAYS_OF_WEEK[i].label,
        dateDisplay: formatShortVN(toLocalISO(d)),
        isToday: toLocalISO(d) === toLocalISO(new Date()),
      };
    });
  }, [weekStart]);

  const rosterByDoctor = useMemo(() => {
    const map = new Map();
    rosterData.forEach((item) => {
      if (!map.has(item.doctorId)) {
        map.set(item.doctorId, {
          doctorId: item.doctorId,
          doctorName: item.doctorName,
          specialty: item.specialty,
          byDate: {},
        });
      }
      map.get(item.doctorId).byDate[item.date] = item;
    });
    return Array.from(map.values());
  }, [rosterData]);

  const renderOverrideTypeBadge = (type) => {
    switch (type) {
      case 'ON_CALL_DUTY':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-rose-50 text-rose-700 border border-rose-200">Trực cấp cứu</span>;
      case 'EXTRA_SHIFT':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-blue-50 text-blue-700 border border-blue-200">Tăng ca</span>;
      case 'DAY_OFF':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-amber-50 text-amber-700 border border-amber-200">Xin nghỉ</span>;
      default:
        return type;
    }
  };

  const renderOverrideStatusBadge = (status) => {
    switch (status) {
      case 'PENDING':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-50 text-amber-700 border border-amber-200">Chờ duyệt</span>;
      case 'APPROVED':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">Đã duyệt</span>;
      case 'REJECTED':
        return <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-slate-100 text-slate-600 border border-slate-200">Từ chối</span>;
      default:
        return status;
    }
  };

  return (
    <div className="space-y-5">
      {/* Toast Alert */}
      {feedback && (
        <div
          className={`fixed top-5 right-5 z-50 max-w-md w-full p-4 rounded-2xl shadow-xl flex items-start gap-3 text-xs font-semibold border ${
            feedback.type === 'success'
              ? 'bg-white text-emerald-800 border-emerald-200'
              : 'bg-white text-rose-800 border-rose-200'
          }`}
        >
          {feedback.type === 'success' ? (
            <CheckCircle2 className="w-4 h-4 text-emerald-500 shrink-0 mt-0.5" />
          ) : (
            <AlertTriangle className="w-4 h-4 text-rose-500 shrink-0 mt-0.5" />
          )}
          <span>{feedback.text}</span>
        </div>
      )}

      {/* Header */}
      <div className="bg-white p-6 rounded-2xl border border-slate-200/80 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold text-blue-600 uppercase tracking-wider mb-1">
            <CalendarClock className="w-4 h-4" />
            Điều phối ca khám & Trực cấp cứu
          </div>
          <h1 className="text-2xl font-bold text-slate-900 tracking-tight">
            {isAdmin ? 'Lịch Làm Việc & Lịch Trực Bác Sĩ' : 'Lịch Làm Việc & Lịch Trực Của Tôi'}
          </h1>
          <p className="text-sm text-slate-500 mt-1">
            {isAdmin
              ? 'Quản lý ca Sáng / Chiều / Tối, phân công trực cấp cứu và xét duyệt đơn xin nghỉ / đổi ca'
              : 'Theo dõi lịch khám cố định, lịch trực được phân công và gửi yêu cầu xin nghỉ hoặc tăng ca'}
          </p>
        </div>

        <div className="flex items-center gap-2.5 shrink-0">
          <button
            type="button"
            onClick={() => {
              if (activeTab === 'ROSTER') fetchRoster();
              else if (activeTab === 'WEEKLY') fetchWeeklyForDoctor(selectedDoctorId);
              else fetchOverrides();
            }}
            className="inline-flex items-center gap-2 px-3.5 py-2.5 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            <span>Làm mới</span>
          </button>

          <button
            type="button"
            onClick={() => {
              setConflictAlert('');
              setOverrideForm((prev) => ({
                ...prev,
                doctorId: selectedDoctorId || (doctors[0]?.id ? String(doctors[0].id) : ''),
                overrideType: isAdmin ? 'ON_CALL_DUTY' : 'DAY_OFF',
              }));
              setShowOverrideModal(true);
            }}
            className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold shadow-md shadow-blue-500/20 transition cursor-pointer"
          >
            <Plus className="w-4 h-4" />
            <span>{isAdmin ? 'Phân Ca / Trực Ngày' : 'Xin Nghỉ / Đổi Ca'}</span>
          </button>
        </div>
      </div>

      {/* Conflict Alert Banner (HTTP 409) */}
      {conflictAlert && (
        <div className="p-4 rounded-2xl bg-rose-50 border border-rose-200 flex items-start justify-between gap-3 text-xs text-rose-800 shadow-xs">
          <div className="flex items-start gap-2.5">
            <ShieldAlert className="w-5 h-5 text-rose-600 shrink-0 mt-0.5" />
            <div>
              <div className="font-bold text-rose-900 mb-0.5">Phát hiện xung đột lịch hẹn đã đặt</div>
              <p className="leading-relaxed">{conflictAlert}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setConflictAlert('')}
            className="p-1 text-rose-400 hover:text-rose-700 rounded-lg"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      )}

      {/* Navigation Tabs */}
      <div className="bg-white p-1.5 rounded-2xl border border-slate-200/80 shadow-xs inline-flex flex-wrap gap-1">
        <button
          type="button"
          onClick={() => setActiveTab('ROSTER')}
          className={`inline-flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition cursor-pointer ${
            activeTab === 'ROSTER' ? 'bg-blue-600 text-white shadow-xs' : 'text-slate-600 hover:bg-slate-100'
          }`}
        >
          <CalendarDays className="w-4 h-4" />
          <span>{isAdmin ? 'Bảng Lịch Trực Tuần' : 'Lịch Trực 14 Ngày Tới'}</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('WEEKLY')}
          className={`inline-flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition cursor-pointer ${
            activeTab === 'WEEKLY' ? 'bg-blue-600 text-white shadow-xs' : 'text-slate-600 hover:bg-slate-100'
          }`}
        >
          <Clock className="w-4 h-4" />
          <span>{isAdmin ? 'Ca Làm Cố Định' : 'Ca Cố Định Của Tôi'}</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('OVERRIDES')}
          className={`inline-flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition cursor-pointer ${
            activeTab === 'OVERRIDES' ? 'bg-blue-600 text-white shadow-xs' : 'text-slate-600 hover:bg-slate-100'
          }`}
        >
          <ShieldAlert className="w-4 h-4" />
          <span>{isAdmin ? 'Duyệt Đơn Nghỉ / Đổi Ca' : 'Yêu Cầu Của Tôi'}</span>
          {pendingCount > 0 && (
            <span className={`px-1.5 py-0.5 rounded-full text-[10px] font-extrabold ${
              activeTab === 'OVERRIDES' ? 'bg-white text-blue-700' : 'bg-amber-100 text-amber-800'
            }`}>
              {pendingCount}
            </span>
          )}
        </button>
      </div>

      {/* TAB 1: ROSTER */}
      {activeTab === 'ROSTER' && (
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
          {isAdmin ? (
            <>
              <div className="p-4 border-b border-slate-100 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setWeekStart((prev) => addDays(prev, -7))}
                    className="p-2 rounded-xl border border-slate-200 hover:bg-slate-50 text-slate-600 cursor-pointer"
                    title="Tuần trước"
                  >
                    <ChevronLeft className="w-4 h-4" />
                  </button>
                  <button
                    type="button"
                    onClick={() => setWeekStart(getMondayOfWeek(new Date()))}
                    className="px-3 py-1.5 rounded-xl border border-slate-200 hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer"
                  >
                    Tuần này
                  </button>
                  <button
                    type="button"
                    onClick={() => setWeekStart((prev) => addDays(prev, 7))}
                    className="p-2 rounded-xl border border-slate-200 hover:bg-slate-50 text-slate-600 cursor-pointer"
                    title="Tuần sau"
                  >
                    <ChevronRight className="w-4 h-4" />
                  </button>
                  <span className="text-xs font-bold text-slate-800 ml-2">
                    {formatShortVN(weekDays[0]?.iso)} — {formatShortVN(weekDays[6]?.iso)}
                  </span>
                </div>

                <div className="flex flex-wrap items-center gap-3 text-[11px] text-slate-600">
                  <span className="inline-flex items-center gap-1">
                    <span className="w-2.5 h-2.5 rounded-sm bg-sky-500"></span> Sáng
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <span className="w-2.5 h-2.5 rounded-sm bg-indigo-500"></span> Chiều
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <span className="w-2.5 h-2.5 rounded-sm bg-purple-500"></span> Tối
                  </span>
                  <span className="inline-flex items-center gap-1 font-semibold text-rose-600">
                    <span className="w-2.5 h-2.5 rounded-full bg-rose-500"></span> Trực cấp cứu
                  </span>
                </div>
              </div>

              {loadingRoster ? (
                <div className="p-12 text-center text-xs text-slate-500">
                  <RefreshCw className="w-5 h-5 animate-spin text-blue-600 mx-auto mb-2" />
                  Đang tải bảng lịch trực tuần...
                </div>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-left border-collapse text-xs">
                    <thead>
                      <tr className="bg-slate-50 border-b border-slate-200">
                        <th className="py-3 px-4 font-bold text-slate-700 min-w-[210px] sticky left-0 bg-slate-50 z-10">
                          Bác sĩ chuyên khoa
                        </th>
                        {weekDays.map((day) => (
                          <th
                            key={day.iso}
                            className={`py-3 px-2.5 text-center font-bold min-w-[125px] ${
                              day.isToday ? 'bg-blue-50 text-blue-700' : 'text-slate-600'
                            }`}
                          >
                            <div>{day.fullLabel}</div>
                            <div className="text-[11px] font-mono font-normal opacity-80">{day.dateDisplay}</div>
                          </th>
                        ))}
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {rosterByDoctor.map((doc) => (
                        <tr key={doc.doctorId} className="hover:bg-slate-50/50">
                          <td className="py-3 px-4 sticky left-0 bg-white border-r border-slate-100">
                            <div className="font-bold text-slate-900">{doc.doctorName}</div>
                            <div className="text-[11px] text-slate-500 truncate max-w-[190px]">{doc.specialty}</div>
                          </td>
                          {weekDays.map((day) => {
                            const cell = doc.byDate[day.iso];
                            const shifts = cell?.shifts || [];
                            return (
                              <td
                                key={day.iso}
                                className={`py-2.5 px-2 align-top border-r border-slate-100 last:border-r-0 ${
                                  day.isToday ? 'bg-blue-50/30' : ''
                                }`}
                              >
                                {cell?.dayOff ? (
                                  <div className="px-2 py-1 rounded-lg bg-amber-50 border border-amber-200 text-amber-700 text-[10px] font-semibold text-center">
                                    Nghỉ phép
                                  </div>
                                ) : shifts.length === 0 ? (
                                  <div className="text-center text-slate-300 text-[11px] py-1">—</div>
                                ) : (
                                  <div className="space-y-1">
                                    {shifts.map((s) => {
                                      const meta = SHIFTS.find((x) => x.key === s.shiftType);
                                      return (
                                        <div
                                          key={s.shiftType}
                                          className={`px-2 py-1 rounded-lg border text-[10px] font-semibold flex items-center justify-between gap-1 ${
                                            s.onCall
                                              ? 'bg-rose-50 text-rose-700 border-rose-200'
                                              : meta?.badgeClass || 'bg-slate-50 text-slate-700 border-slate-200'
                                          }`}
                                        >
                                          <span>{meta?.label || s.displayName}</span>
                                          {s.onCall && (
                                            <span className="px-1 py-0.2 rounded bg-rose-600 text-white text-[9px] font-bold">
                                              TRỰC
                                            </span>
                                          )}
                                        </div>
                                      );
                                    })}
                                  </div>
                                )}
                              </td>
                            );
                          })}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          ) : (
            /* Doctor 14-day effective schedule cards */
            <div className="p-5">
              <h2 className="text-sm font-bold text-slate-900 mb-4">Lịch trực & Ca khám 14 ngày tới của bạn</h2>
              {loadingRoster ? (
                <div className="py-10 text-center text-xs text-slate-500">
                  <RefreshCw className="w-5 h-5 animate-spin text-blue-600 mx-auto mb-2" />
                  Đang tải lịch trực...
                </div>
              ) : (
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-3">
                  {rosterData.map((day) => (
                    <div
                      key={day.date}
                      className={`p-3.5 rounded-xl border ${
                        day.onCall
                          ? 'border-rose-200 bg-rose-50/40'
                          : day.shifts.length > 0
                          ? 'border-slate-200 bg-white'
                          : 'border-slate-100 bg-slate-50/70'
                      }`}
                    >
                      <div className="flex items-center justify-between mb-2">
                        <span className="font-bold text-xs text-slate-900">{formatShortVN(day.date)} ({day.date})</span>
                        {day.onCall && (
                          <span className="px-2 py-0.5 rounded-full bg-rose-600 text-white text-[10px] font-bold">
                            Trực cấp cứu
                          </span>
                        )}
                      </div>
                      {day.dayOff ? (
                        <div className="text-xs text-amber-700 font-semibold">Nghỉ phép ({day.dayOffReason || 'Đã duyệt'})</div>
                      ) : day.shifts.length === 0 ? (
                        <div className="text-xs text-slate-400">Không có ca làm</div>
                      ) : (
                        <div className="space-y-1.5">
                          {day.shifts.map((s) => (
                            <div
                              key={s.shiftType}
                              className="px-2.5 py-1.5 rounded-lg bg-white border border-slate-200 text-xs flex items-center justify-between"
                            >
                              <span className="font-semibold text-slate-800">{s.displayName}</span>
                              <span className="font-mono text-[11px] text-slate-500">
                                {s.startTime}–{s.endTime}
                              </span>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* TAB 2: WEEKLY TEMPLATE MATRIX */}
      {activeTab === 'WEEKLY' && (
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-4 border-b border-slate-100">
            {isAdmin ? (
              <div className="flex items-center gap-3">
                <label className="text-xs font-bold text-slate-700">Chọn bác sĩ:</label>
                <select
                  value={selectedDoctorId}
                  onChange={(e) => setSelectedDoctorId(e.target.value)}
                  className="px-3.5 py-2 rounded-xl border border-slate-200 bg-slate-50 text-xs font-semibold text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                >
                  {doctors.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.fullName} — {d.specialty}
                    </option>
                  ))}
                </select>
              </div>
            ) : (
              <div className="text-xs font-semibold text-slate-600 flex items-center gap-2">
                <Stethoscope className="w-4 h-4 text-teal-600" />
                <span>Lịch làm việc cố định hàng tuần của bạn (chỉ Admin mới có quyền thay đổi trực tiếp)</span>
              </div>
            )}

            {isAdmin && (
              <button
                type="button"
                onClick={handleSaveWeekly}
                disabled={savingWeekly || loadingWeekly}
                className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold shadow-xs transition disabled:opacity-50 cursor-pointer"
              >
                {savingWeekly ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Save className="w-3.5 h-3.5" />}
                <span>Lưu Lịch Cố Định</span>
              </button>
            )}
          </div>

          {loadingWeekly ? (
            <div className="py-12 text-center text-xs text-slate-500">
              <RefreshCw className="w-5 h-5 animate-spin text-blue-600 mx-auto mb-2" />
              Đang tải ma trận ca làm...
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse text-xs">
                <thead>
                  <tr className="bg-slate-50 border-b border-slate-200">
                    <th className="py-3 px-4 font-bold text-slate-700 min-w-[160px]">Khung ca làm việc</th>
                    {DAYS_OF_WEEK.map((d) => (
                      <th key={d.key} className="py-3 px-2 text-center font-bold text-slate-700 min-w-[115px]">
                        {d.label}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {SHIFTS.map((shift) => (
                    <tr key={shift.key}>
                      <td className="py-3 px-4">
                        <div className="font-bold text-slate-900">{shift.label}</div>
                        <div className="text-[11px] font-mono text-slate-500">{shift.time}</div>
                      </td>
                      {DAYS_OF_WEEK.map((day) => {
                        const cell = weeklyMatrix[`${day.key}_${shift.key}`];
                        const isActive = Boolean(cell?.active);
                        const isOnCall = Boolean(cell?.onCall);
                        return (
                          <td key={day.key} className="py-2.5 px-2 text-center">
                            <div
                              onClick={() => toggleShiftCell(day.key, shift.key)}
                              className={`p-2 rounded-xl border transition select-none ${
                                isAdmin ? 'cursor-pointer' : ''
                              } ${
                                isActive
                                  ? isOnCall
                                    ? 'bg-rose-50 border-rose-300 text-rose-800 shadow-2xs'
                                    : 'bg-blue-50 border-blue-300 text-blue-800 shadow-2xs'
                                  : 'bg-slate-50/70 border-slate-200 text-slate-400 hover:bg-slate-100/70'
                              }`}
                            >
                              <div className="flex items-center justify-center gap-1 font-bold text-[11px]">
                                {isActive ? <Check className="w-3.5 h-3.5" /> : <span>Nghỉ</span>}
                                {isActive && <span>Có ca</span>}
                              </div>
                              {isActive && (
                                <button
                                  type="button"
                                  onClick={(e) => toggleOnCallCell(e, day.key, shift.key)}
                                  className={`mt-1.5 w-full py-0.5 px-1.5 rounded-md text-[10px] font-bold transition ${
                                    isOnCall
                                      ? 'bg-rose-600 text-white'
                                      : 'bg-white/80 text-slate-500 border border-slate-200 hover:text-rose-600'
                                  }`}
                                  title={isAdmin ? 'Bấm để bật/tắt Trực cấp cứu' : ''}
                                >
                                  {isOnCall ? 'Trực cấp cứu' : 'Ca thường'}
                                </button>
                              )}
                            </div>
                          </td>
                        );
                      })}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* TAB 3: OVERRIDES & APPROVALS */}
      {activeTab === 'OVERRIDES' && (
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
          <div className="p-4 border-b border-slate-100 flex flex-wrap items-center justify-between gap-3">
            <div className="inline-flex p-1 bg-slate-100 rounded-xl text-xs font-semibold">
              {[
                { key: 'PENDING', label: 'Chờ duyệt' },
                { key: 'APPROVED', label: 'Đã duyệt' },
                { key: 'REJECTED', label: 'Từ chối' },
                { key: 'ALL', label: 'Tất cả' },
              ].map((f) => (
                <button
                  key={f.key}
                  type="button"
                  onClick={() => setOverrideFilter(f.key)}
                  className={`px-3 py-1.5 rounded-lg transition cursor-pointer ${
                    overrideFilter === f.key ? 'bg-white text-blue-700 shadow-xs font-bold' : 'text-slate-600'
                  }`}
                >
                  {f.label}
                </button>
              ))}
            </div>
          </div>

          {loadingOverrides ? (
            <div className="p-12 text-center text-xs text-slate-500">
              <RefreshCw className="w-5 h-5 animate-spin text-blue-600 mx-auto mb-2" />
              Đang tải danh sách yêu cầu...
            </div>
          ) : overrides.length === 0 ? (
            <div className="p-12 text-center text-xs text-slate-400">
              Không có yêu cầu thay đổi lịch / phân công trực nào ở trạng thái này.
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse text-xs">
                <thead>
                  <tr className="bg-slate-50 border-b border-slate-100 text-[11px] font-semibold uppercase text-slate-500">
                    <th className="py-3 px-4">Bác sĩ</th>
                    <th className="py-3 px-4">Ngày áp dụng</th>
                    <th className="py-3 px-4">Ca</th>
                    <th className="py-3 px-4">Loại yêu cầu</th>
                    <th className="py-3 px-4">Lý do / Ghi chú</th>
                    <th className="py-3 px-4">Trạng thái</th>
                    <th className="py-3 px-4 text-right">Thao tác</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {overrides.map((ov) => (
                    <tr key={ov.id} className="hover:bg-slate-50/60">
                      <td className="py-3 px-4">
                        <div className="font-bold text-slate-900">{ov.doctorName}</div>
                        <div className="text-[11px] text-slate-500">{ov.specialty}</div>
                      </td>
                      <td className="py-3 px-4 font-mono font-semibold text-slate-800">{ov.workDate}</td>
                      <td className="py-3 px-4 font-medium text-slate-700">{ov.shiftDisplayName}</td>
                      <td className="py-3 px-4">{renderOverrideTypeBadge(ov.overrideType)}</td>
                      <td className="py-3 px-4 max-w-xs">
                        <div className="text-slate-700">{ov.reason || '—'}</div>
                        {ov.adminNote && (
                          <div className="text-[11px] text-blue-600 mt-0.5">Phản hồi Admin: {ov.adminNote}</div>
                        )}
                      </td>
                      <td className="py-3 px-4">{renderOverrideStatusBadge(ov.status)}</td>
                      <td className="py-3 px-4 text-right">
                        <div className="inline-flex items-center gap-1.5">
                          {isAdmin && ov.status === 'PENDING' && (
                            <>
                              <button
                                type="button"
                                onClick={() => {
                                  setReviewingItem(ov);
                                  setReviewStatus('APPROVED');
                                  setReviewNote('');
                                }}
                                className="px-2.5 py-1 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-700 font-bold border border-emerald-200 cursor-pointer"
                              >
                                Duyệt
                              </button>
                              <button
                                type="button"
                                onClick={() => {
                                  setReviewingItem(ov);
                                  setReviewStatus('REJECTED');
                                  setReviewNote('');
                                }}
                                className="px-2.5 py-1 rounded-lg bg-rose-50 hover:bg-rose-100 text-rose-700 font-bold border border-rose-200 cursor-pointer"
                              >
                                Từ chối
                              </button>
                            </>
                          )}
                          {(isAdmin || ov.status === 'PENDING') && (
                            <button
                              type="button"
                              onClick={() => handleDeleteOverride(ov.id)}
                              className="p-1.5 text-slate-400 hover:text-rose-600 rounded-lg hover:bg-rose-50 cursor-pointer"
                              title="Xóa"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* MODAL: TẠO PHÂN CA / XIN NGHỈ / TRỰC */}
      {showOverrideModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl border border-slate-200 space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <h3 className="font-bold text-slate-900 text-base">
                {isAdmin ? 'Phân Công Lịch Trực / Thay Đổi Ca Theo Ngày' : 'Gửi Yêu Cầu Xin Nghỉ / Đổi Ca'}
              </h3>
              <button
                type="button"
                onClick={() => setShowOverrideModal(false)}
                className="p-1 text-slate-400 hover:text-slate-700"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <form onSubmit={handleCreateOverride} className="space-y-3.5 text-xs">
              {isAdmin && (
                <div>
                  <label className="block font-bold text-slate-700 mb-1">Bác sĩ *</label>
                  <select
                    value={overrideForm.doctorId}
                    onChange={(e) => setOverrideForm({ ...overrideForm, doctorId: e.target.value })}
                    className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50 font-medium"
                    required
                  >
                    {doctors.map((d) => (
                      <option key={d.id} value={d.id}>{d.fullName}</option>
                    ))}
                  </select>
                </div>
              )}

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">Ngày áp dụng *</label>
                  <input
                    type="date"
                    min={toLocalISO(new Date())}
                    value={overrideForm.workDate}
                    onChange={(e) => setOverrideForm({ ...overrideForm, workDate: e.target.value })}
                    className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50"
                    required
                  />
                </div>

                <div>
                  <label className="block font-bold text-slate-700 mb-1">Loại thay đổi *</label>
                  <select
                    value={overrideForm.overrideType}
                    onChange={(e) => setOverrideForm({ ...overrideForm, overrideType: e.target.value })}
                    className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50 font-medium"
                  >
                    <option value="ON_CALL_DUTY">Trực cấp cứu</option>
                    <option value="EXTRA_SHIFT">Tăng ca khám</option>
                    <option value="DAY_OFF">Nghỉ phép / Báo nghỉ</option>
                  </select>
                </div>
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">Ca áp dụng *</label>
                <select
                  value={overrideForm.shiftType}
                  onChange={(e) => setOverrideForm({ ...overrideForm, shiftType: e.target.value })}
                  className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50 font-medium"
                >
                  {overrideForm.overrideType === 'DAY_OFF' && (
                    <option value="FULL_DAY">Nghỉ cả ngày</option>
                  )}
                  <option value="MORNING">Ca Sáng (08:00 - 12:00)</option>
                  <option value="AFTERNOON">Ca Chiều (13:30 - 17:30)</option>
                  <option value="EVENING">Ca Tối / Trực (18:00 - 20:30)</option>
                </select>
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">Lý do / Ghi chú</label>
                <textarea
                  rows={3}
                  value={overrideForm.reason}
                  onChange={(e) => setOverrideForm({ ...overrideForm, reason: e.target.value })}
                  placeholder="Nhập lý do xin nghỉ hoặc phân công ca trực..."
                  className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50 resize-none"
                />
              </div>

              <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setShowOverrideModal(false)}
                  className="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 font-semibold"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  disabled={submittingOverride}
                  className="px-5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold disabled:opacity-50"
                >
                  {submittingOverride ? 'Đang xử lý...' : isAdmin ? 'Lưu phân công' : 'Gửi yêu cầu'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* MODAL: DUYỆT / TỪ CHỐI ĐƠN */}
      {reviewingItem && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl border border-slate-200 space-y-4 text-xs">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <h3 className="font-bold text-slate-900 text-base">
                {reviewStatus === 'APPROVED' ? 'Xác Nhận Duyệt Yêu Cầu' : 'Từ Chối Yêu Cầu'}
              </h3>
              <button type="button" onClick={() => setReviewingItem(null)} className="text-slate-400 hover:text-slate-700">
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="p-3 rounded-xl bg-slate-50 border border-slate-200 space-y-1">
              <div><strong>Bác sĩ:</strong> {reviewingItem.doctorName}</div>
              <div><strong>Ngày:</strong> {reviewingItem.workDate} · <strong>Ca:</strong> {reviewingItem.shiftDisplayName}</div>
              <div><strong>Lý do:</strong> {reviewingItem.reason || 'Không có'}</div>
            </div>

            <div>
              <label className="block font-bold text-slate-700 mb-1">Ghi chú phản hồi (tùy chọn)</label>
              <textarea
                rows={2}
                value={reviewNote}
                onChange={(e) => setReviewNote(e.target.value)}
                placeholder="VD: Đã sắp xếp bác sĩ trực thay..."
                className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50 resize-none"
              />
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setReviewingItem(null)}
                className="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 font-semibold"
              >
                Đóng
              </button>
              <button
                type="button"
                disabled={submittingReview}
                onClick={handleConfirmReview}
                className={`px-5 py-2 rounded-xl text-white font-bold disabled:opacity-50 ${
                  reviewStatus === 'APPROVED' ? 'bg-emerald-600 hover:bg-emerald-700' : 'bg-rose-600 hover:bg-rose-700'
                }`}
              >
                {submittingReview ? 'Đang xử lý...' : reviewStatus === 'APPROVED' ? 'Xác nhận duyệt' : 'Xác nhận từ chối'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default SchedulesManagementPage;
