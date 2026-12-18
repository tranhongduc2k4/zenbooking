import React, { useState, useEffect } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import {
  Sparkles,
  Stethoscope,
  AlertTriangle,
  ShieldAlert,
  Camera,
  X,
  Send,
  RefreshCw,
  CalendarPlus,
  Clock,
  CheckCircle2,
  PhoneCall,
  HeartPulse,
  History,
  Trash2,
  ArrowRight,
  Info,
  Lightbulb,
  HelpCircle,
  Ban,
  ClipboardCheck,
  ChevronDown,
  ChevronUp,
  ShieldCheck
} from 'lucide-react';
import aiDiagnosisApi from '../../services/aiDiagnosisApi';

const SYMPTOM_CHIPS = [
  'Đau nhức răng',
  'Ê buốt khi ăn nóng/lạnh',
  'Sưng nướu / sưng má',
  'Chảy máu chân răng',
  'Đau răng khôn / hàm trong',
  'Răng lung lay / mất răng',
  'Hôi miệng / nhiều vôi răng',
  'Răng ố vàng / xỉn màu',
  'Răng hô / móm / khấp khểnh',
  'Sứt mẻ / sâu lỗ lớn',
];

const TOOTH_AREAS = [
  'Chưa xác định rõ',
  'Răng hàm trong cùng (răng khôn)',
  'Răng hàm bên trái',
  'Răng hàm bên phải',
  'Răng cửa hàm trên',
  'Răng cửa hàm dưới',
  'Toàn bộ nướu / nhiều răng',
];

const DURATIONS = [
  'Mới xuất hiện hôm nay',
  '2–3 ngày gần đây',
  'Khoảng 1 tuần',
  'Trên 2 tuần',
  'Kéo dài nhiều tháng / Khám định kỳ',
];

const resizeImageToBase64 = (file) => {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('Không thể đọc tệp ảnh'));
    reader.onload = (ev) => {
      const img = new Image();
      img.onerror = () => reject(new Error('Tệp không phải định dạng ảnh hợp lệ'));
      img.onload = () => {
        const maxDim = 1024;
        let { width, height } = img;
        if (width > maxDim || height > maxDim) {
          if (width >= height) {
            height = Math.round((height * maxDim) / width);
            width = maxDim;
          } else {
            width = Math.round((width * maxDim) / height);
            height = maxDim;
          }
        }
        const canvas = document.createElement('canvas');
        canvas.width = width;
        canvas.height = height;
        const ctx = canvas.getContext('2d');
        ctx.drawImage(img, 0, 0, width, height);
        const dataUrl = canvas.toDataURL('image/jpeg', 0.85);
        resolve(dataUrl);
      };
      img.src = ev.target.result;
    };
    reader.readAsDataURL(file);
  });
};

const AiDiagnosisPage = () => {
  const navigate = useNavigate();
  const isLoggedIn = Boolean(localStorage.getItem('access_token'));

  const [selectedSymptoms, setSelectedSymptoms] = useState([]);
  const [toothArea, setToothArea] = useState(TOOTH_AREAS[0]);
  const [painLevel, setPainLevel] = useState(4);
  const [duration, setDuration] = useState(DURATIONS[0]);
  const [symptomsText, setSymptomsText] = useState('');
  const [imagePreview, setImagePreview] = useState('');
  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState(null);

  const [history, setHistory] = useState([]);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const [expandedHistoryId, setExpandedHistoryId] = useState(null);

  const fetchHistory = async () => {
    if (!isLoggedIn) return;
    try {
      setLoadingHistory(true);
      const res = await aiDiagnosisApi.getHistory();
      setHistory(Array.isArray(res) ? res : (res?.data || []));
    } catch (err) {
      console.warn('Không thể tải lịch sử chẩn đoán:', err);
    } finally {
      setLoadingHistory(false);
    }
  };

  useEffect(() => {
    fetchHistory();
  }, [isLoggedIn]);

  const toggleSymptom = (chip) => {
    setSelectedSymptoms((prev) =>
      prev.includes(chip) ? prev.filter((item) => item !== chip) : [...prev, chip]
    );
  };

  const handleImageChange = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      setError('');
      const compressed = await resizeImageToBase64(file);
      setImagePreview(compressed);
    } catch (err) {
      setError(err.message || 'Không thể xử lý ảnh tải lên.');
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (selectedSymptoms.length === 0 && !symptomsText.trim() && !imagePreview) {
      setError('Vui lòng chọn ít nhất một triệu chứng, mô tả tình trạng hoặc tải ảnh răng miệng!');
      return;
    }

    try {
      setError('');
      setAnalyzing(true);
      const res = await aiDiagnosisApi.analyze({
        selectedSymptoms,
        symptomsText: symptomsText.trim(),
        toothArea,
        painLevel,
        duration,
        imageBase64: imagePreview || null,
        imageMimeType: imagePreview ? 'image/jpeg' : null,
      });
      setResult(res);
      if (isLoggedIn) {
        fetchHistory();
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Có lỗi xảy ra khi phân tích triệu chứng. Vui lòng thử lại!');
    } finally {
      setAnalyzing(false);
    }
  };

  const handleDeleteHistory = async (id) => {
    try {
      await aiDiagnosisApi.deleteHistory(id);
      setHistory((prev) => prev.filter((h) => h.id !== id));
    } catch (err) {
      console.error('Lỗi xóa lịch sử:', err);
    }
  };

  const handleBookDoctor = (doc) => {
    const topService = result?.recommendedServices?.[0];
    const params = new URLSearchParams();
    if (doc?.doctorId) params.set('doctorId', String(doc.doctorId));
    if (topService?.serviceId) params.set('serviceId', String(topService.serviceId));
    if (doc?.nextAvailableDate) params.set('date', doc.nextAvailableDate);
    if (doc?.nextAvailableTime) params.set('time', doc.nextAvailableTime);
    if (result?.bookingSummaryNote) params.set('note', result.bookingSummaryNote);
    params.set('fromAi', '1');

    const targetUrl = `/booking?${params.toString()}`;
    if (localStorage.getItem('access_token')) {
      navigate(targetUrl);
    } else {
      navigate(`/login?redirect=${encodeURIComponent(targetUrl)}`, {
        state: {
          fromDoctor: doc.fullName,
          redirect: targetUrl,
        },
      });
    }
  };

  const urgencyStyles = (level) => {
    switch (level) {
      case 'EMERGENCY':
        return {
          wrap: 'bg-rose-50 border-rose-300 text-rose-900',
          badge: 'bg-rose-600 text-white',
        };
      case 'HIGH':
        return {
          wrap: 'bg-amber-50 border-amber-300 text-amber-900',
          badge: 'bg-amber-600 text-white',
        };
      case 'LOW':
        return {
          wrap: 'bg-emerald-50 border-emerald-300 text-emerald-900',
          badge: 'bg-emerald-600 text-white',
        };
      default:
        return {
          wrap: 'bg-blue-50 border-blue-300 text-blue-900',
          badge: 'bg-blue-600 text-white',
        };
    }
  };

  const formatMoney = (val) => {
    const n = Number(val) || 0;
    return n === 0 ? 'Miễn phí' : `${new Intl.NumberFormat('vi-VN').format(n)}đ`;
  };

  return (
    <div className="max-w-7xl mx-auto py-6 px-4 sm:px-6 space-y-6">
      {/* Header */}
      <div className="bg-gradient-to-r from-blue-600 via-indigo-600 to-cyan-600 rounded-2xl p-6 text-white shadow-md relative overflow-hidden">
        <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div className="space-y-1.5 max-w-2xl">
            <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white/15 text-xs font-semibold">
              <Sparkles className="w-3.5 h-3.5 text-cyan-200" />
              <span>Trợ Lý Sàng Lọc Nha Khoa AI</span>
            </div>
            <h1 className="text-2xl sm:text-3xl font-extrabold tracking-tight">
              Chẩn Đoán Triệu Chứng & Tìm Bác Sĩ Phù Hợp
            </h1>
            <p className="text-sm text-blue-100 leading-relaxed">
              Mô tả triệu chứng hoặc tải ảnh vùng răng miệng để AI gợi ý nguyên nhân sơ bộ, mức độ ưu tiên,
              chuyên khoa phù hợp và bác sĩ đang có ca khám gần nhất.
            </p>
          </div>
          <Link
            to="/booking"
            className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-white text-blue-700 font-bold text-xs shadow-sm hover:bg-blue-50 transition shrink-0 self-start md:self-center"
          >
            <CalendarPlus className="w-4 h-4" />
            <span>Đặt lịch trực tiếp</span>
          </Link>
        </div>
      </div>

      {/* Main 2-column grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* LEFT: Input Form */}
        <form onSubmit={handleSubmit} className="lg:col-span-5 bg-white rounded-2xl border border-slate-200 shadow-xs p-5 space-y-5">
          <div>
            <h2 className="text-base font-bold text-slate-900 flex items-center gap-2">
              <HeartPulse className="w-5 h-5 text-blue-600" />
              Thông tin triệu chứng răng miệng
            </h2>
            <p className="text-xs text-slate-500 mt-0.5">Chọn nhanh triệu chứng hoặc mô tả chi tiết để AI phân tích chính xác hơn</p>
          </div>

          {error && (
            <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-start gap-2">
              <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          {/* Symptom chips */}
          <div>
            <label className="block text-xs font-bold text-slate-700 mb-2">
              1. Triệu chứng bạn đang gặp (chọn nhiều):
            </label>
            <div className="flex flex-wrap gap-2">
              {SYMPTOM_CHIPS.map((chip) => {
                const active = selectedSymptoms.includes(chip);
                return (
                  <button
                    key={chip}
                    type="button"
                    onClick={() => toggleSymptom(chip)}
                    className={`px-3 py-1.5 rounded-xl text-xs font-semibold border transition cursor-pointer ${
                      active
                        ? 'bg-blue-600 text-white border-blue-600 shadow-2xs'
                        : 'bg-slate-50 text-slate-700 border-slate-200 hover:border-blue-300'
                    }`}
                  >
                    {chip}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Tooth area & Duration */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-bold text-slate-700 mb-1.5">2. Vị trí răng / vùng miệng:</label>
              <select
                value={toothArea}
                onChange={(e) => setToothArea(e.target.value)}
                className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50 text-xs font-medium text-slate-800"
              >
                {TOOTH_AREAS.map((area) => (
                  <option key={area} value={area}>{area}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-bold text-slate-700 mb-1.5">3. Thời gian xuất hiện:</label>
              <select
                value={duration}
                onChange={(e) => setDuration(e.target.value)}
                className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50 text-xs font-medium text-slate-800"
              >
                {DURATIONS.map((d) => (
                  <option key={d} value={d}>{d}</option>
                ))}
              </select>
            </div>
          </div>

          {/* Pain level */}
          <div>
            <div className="flex items-center justify-between mb-1.5">
              <label className="text-xs font-bold text-slate-700">4. Mức độ đau / khó chịu:</label>
              <span className={`px-2 py-0.5 rounded-md text-xs font-extrabold ${
                painLevel >= 8 ? 'bg-rose-100 text-rose-700'
                  : painLevel >= 5 ? 'bg-amber-100 text-amber-700'
                  : 'bg-emerald-100 text-emerald-700'
              }`}>
                {painLevel}/10
              </span>
            </div>
            <input
              type="range"
              min={1}
              max={10}
              value={painLevel}
              onChange={(e) => setPainLevel(Number(e.target.value))}
              className="w-full accent-blue-600 cursor-pointer"
            />
            <div className="flex justify-between text-[10px] text-slate-400 mt-0.5">
              <span>1 (Nhẹ / Thẩm mỹ)</span>
              <span>5 (Trung bình)</span>
              <span>10 (Đau dữ dội)</span>
            </div>
          </div>

          {/* Free text */}
          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1.5">
              5. Mô tả chi tiết thêm (tùy chọn):
            </label>
            <textarea
              rows={3}
              value={symptomsText}
              onChange={(e) => setSymptomsText(e.target.value)}
              placeholder="VD: Đau nhức răng khôn hàm dưới bên phải 2 ngày nay, hơi sưng má và khó nhai..."
              className="w-full p-3 rounded-xl border border-slate-200 bg-slate-50 text-xs text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-400 focus:bg-white resize-none"
            />
          </div>

          {/* Photo upload */}
          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1.5">
              6. Ảnh chụp vùng răng / nướu (tùy chọn):
            </label>
            {imagePreview ? (
              <div className="relative rounded-xl overflow-hidden border border-slate-200 bg-slate-50 p-2">
                <img src={imagePreview} alt="Ảnh răng tải lên" className="max-h-48 mx-auto rounded-lg object-contain" />
                <button
                  type="button"
                  onClick={() => setImagePreview('')}
                  className="absolute top-3 right-3 p-1.5 rounded-full bg-slate-900/70 text-white hover:bg-rose-600 transition cursor-pointer"
                  title="Xóa ảnh"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
            ) : (
              <label className="flex flex-col items-center justify-center p-4 rounded-xl border-2 border-dashed border-slate-200 hover:border-blue-400 hover:bg-blue-50/30 transition cursor-pointer text-center">
                <Camera className="w-6 h-6 text-slate-400 mb-1" />
                <span className="text-xs font-semibold text-slate-600">Chọn ảnh rõ vùng răng hoặc nướu</span>
                <span className="text-[11px] text-slate-400 mt-0.5">Hỗ trợ JPG, PNG, WebP (tự động nén gọn)</span>
                <input
                  type="file"
                  accept="image/*"
                  onChange={handleImageChange}
                  className="hidden"
                />
              </label>
            )}
          </div>

          <button
            type="submit"
            disabled={analyzing}
            className="w-full py-3 px-4 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-sm shadow-md shadow-blue-500/20 flex items-center justify-center gap-2 transition disabled:opacity-60 cursor-pointer"
          >
            {analyzing ? (
              <>
                <RefreshCw className="w-4 h-4 animate-spin" />
                <span>AI đang phân tích triệu chứng...</span>
              </>
            ) : (
              <>
                <Send className="w-4 h-4" />
                <span>Phân Tích & Tìm Bác Sĩ Phù Hợp</span>
              </>
            )}
          </button>
        </form>

        {/* RIGHT: Results & History */}
        <div className="lg:col-span-7 space-y-5">
          {!result ? (
            <div className="bg-white rounded-2xl border border-slate-200 shadow-xs p-8 text-center space-y-3">
              <div className="w-14 h-14 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center mx-auto">
                <Stethoscope className="w-7 h-7" />
              </div>
              <h3 className="text-base font-bold text-slate-900">Sẵn sàng sàng lọc triệu chứng nha khoa</h3>
              <p className="text-xs text-slate-500 max-w-md mx-auto leading-relaxed">
                Sau khi bạn gửi thông tin, hệ thống sẽ đánh giá mức độ khẩn cấp, liệt kê các khả năng thường gặp,
                đề xuất dịch vụ và tìm bác sĩ chuyên khoa đang có ca trực phù hợp nhất.
              </p>
              <div className="pt-2 flex flex-wrap justify-center gap-2 text-[11px]">
                <button
                  type="button"
                  onClick={() => {
                    setSelectedSymptoms(['Đau răng khôn / hàm trong', 'Sưng nướu / sưng má']);
                    setToothArea('Răng hàm trong cùng (răng khôn)');
                    setPainLevel(8);
                    setSymptomsText('Đau nhức răng khôn hàm dưới 2 ngày, hơi sưng má và khó há miệng.');
                  }}
                  className="px-3 py-1.5 rounded-lg bg-slate-100 hover:bg-blue-50 hover:text-blue-700 text-slate-600 font-medium cursor-pointer"
                >
                  Thử mẫu: Đau răng khôn
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setSelectedSymptoms(['Chảy máu chân răng', 'Hôi miệng / nhiều vôi răng']);
                    setToothArea('Toàn bộ nướu / nhiều răng');
                    setPainLevel(3);
                    setSymptomsText('Chảy máu chân răng khi đánh răng buổi sáng.');
                  }}
                  className="px-3 py-1.5 rounded-lg bg-slate-100 hover:bg-blue-50 hover:text-blue-700 text-slate-600 font-medium cursor-pointer"
                >
                  Thử mẫu: Viêm nướu / Chảy máu
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setSelectedSymptoms(['Răng ố vàng / xỉn màu']);
                    setToothArea('Răng cửa hàm trên');
                    setPainLevel(1);
                    setSymptomsText('Muốn tẩy trắng răng thẩm mỹ trước sự kiện.');
                  }}
                  className="px-3 py-1.5 rounded-lg bg-slate-100 hover:bg-blue-50 hover:text-blue-700 text-slate-600 font-medium cursor-pointer"
                >
                  Thử mẫu: Tẩy trắng thẩm mỹ
                </button>
              </div>
            </div>
          ) : (
            <div className="space-y-4">
              {/* Disclaimer */}
              <div className="p-3.5 rounded-xl bg-slate-100 border border-slate-200 text-xs text-slate-600 flex items-start gap-2.5">
                <Info className="w-4 h-4 text-slate-500 shrink-0 mt-0.5" />
                <span>{result.disclaimer}</span>
              </div>

              {/* Urgency Banner */}
              {(() => {
                const st = urgencyStyles(result.urgencyLevel);
                return (
                  <div className={`p-5 rounded-2xl border ${st.wrap} space-y-2`}>
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <span className={`px-2.5 py-1 rounded-lg text-xs font-extrabold ${st.badge}`}>
                          {result.urgencyLabel}
                        </span>
                        <span className="text-[11px] font-semibold opacity-75">
                          Chuyên khoa: {result.recommendedSpecialty}
                        </span>
                      </div>
                      <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-white/70 border border-black/10">
                        {result.aiSource === 'GEMINI' ? '✨ Gemini AI' : '⚡ Sàng lọc lâm sàng'}
                      </span>
                    </div>
                    <p className="text-xs leading-relaxed">{result.urgencyExplanation}</p>
                    {result.urgencyLevel === 'EMERGENCY' && (
                      <div className="pt-1 flex items-center gap-2 text-xs font-bold text-rose-700">
                        <PhoneCall className="w-4 h-4" />
                        <span>Nếu đau dữ dội hoặc sưng lan nhanh, gọi ngay Hotline cấp cứu: 1900 8888</span>
                      </div>
                    )}
                  </div>
                );
              })()}

              {/* NEW: Nguyên Nhân, Cách Giảm Đau & Lời Khuyên Dành Cho Bạn */}
              <div className="space-y-4">
                <div className="bg-gradient-to-br from-indigo-50 via-blue-50/70 to-white rounded-2xl border border-indigo-200 p-5 space-y-3 shadow-xs">
                  <div className="flex items-center gap-2 text-indigo-900">
                    <div className="w-8 h-8 rounded-xl bg-indigo-600 text-white flex items-center justify-center shrink-0">
                      <Lightbulb className="w-4 h-4" />
                    </div>
                    <div>
                      <h3 className="text-sm font-bold">Lời Khuyên & Tư Vấn Dành Riêng Cho Bạn</h3>
                      <p className="text-[11px] text-indigo-700">Tổng hợp nguyên nhân, cách giảm đau an toàn và hướng dẫn chăm sóc phù hợp</p>
                    </div>
                  </div>
                  {result.overallAdvice && (
                    <p className="text-xs text-slate-700 leading-relaxed bg-white/85 p-3.5 rounded-xl border border-indigo-100">
                      {result.overallAdvice}
                    </p>
                  )}
                  {result.allergyWarning && (
                    <div className="p-3 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-900 flex items-start gap-2">
                      <ShieldCheck className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
                      <span><strong>Lưu ý dị ứng từ hồ sơ của bạn:</strong> {result.allergyWarning}</span>
                    </div>
                  )}
                </div>

                {/* Nguyên nhân & Cách giảm đau tạm thời */}
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  {result.possibleCauses?.length > 0 && (
                    <div className="bg-white rounded-2xl border border-amber-200/80 shadow-xs p-5 space-y-2.5">
                      <h3 className="text-sm font-bold text-amber-900 flex items-center gap-1.5">
                        <HelpCircle className="w-4 h-4 text-amber-600" />
                        Nguyên nhân có thể gây ra
                      </h3>
                      <ul className="space-y-1.5 text-xs text-slate-600 list-disc pl-4">
                        {result.possibleCauses.map((item, idx) => (
                          <li key={idx} className="leading-relaxed">{item}</li>
                        ))}
                      </ul>
                    </div>
                  )}

                  {result.painReliefTips?.length > 0 && (
                    <div className="bg-white rounded-2xl border border-teal-200/80 shadow-xs p-5 space-y-2.5">
                      <h3 className="text-sm font-bold text-teal-900 flex items-center gap-1.5">
                        <HeartPulse className="w-4 h-4 text-teal-600" />
                        Cách giảm đau & xoa dịu tạm thời
                      </h3>
                      <ul className="space-y-1.5 text-xs text-slate-600 list-disc pl-4">
                        {result.painReliefTips.map((item, idx) => (
                          <li key={idx} className="leading-relaxed">{item}</li>
                        ))}
                      </ul>
                      <p className="text-[11px] text-teal-700 bg-teal-50 px-2.5 py-1.5 rounded-lg border border-teal-100">
                        Lưu ý: Không tự ý mua kháng sinh hoặc đặt thuốc trực tiếp lên nướu/lỗ sâu.
                      </p>
                    </div>
                  )}
                </div>

                {/* Nên làm / Cần tránh / Chuẩn bị khám / Cảnh báo đỏ */}
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <div className="bg-white rounded-2xl border border-emerald-200/80 shadow-xs p-5 space-y-2.5">
                    <h3 className="text-sm font-bold text-emerald-800 flex items-center gap-1.5">
                      <CheckCircle2 className="w-4 h-4 text-emerald-600" />
                      Nên làm ngay tại nhà
                    </h3>
                    <ul className="space-y-1.5 text-xs text-slate-600 list-disc pl-4">
                      {(result.homeCareAdvice || []).map((item, idx) => (
                        <li key={idx} className="leading-relaxed">{item}</li>
                      ))}
                    </ul>
                  </div>

                  {result.thingsToAvoid?.length > 0 && (
                    <div className="bg-white rounded-2xl border border-orange-200/80 shadow-xs p-5 space-y-2.5">
                      <h3 className="text-sm font-bold text-orange-800 flex items-center gap-1.5">
                        <Ban className="w-4 h-4 text-orange-600" />
                        Điều cần tránh
                      </h3>
                      <ul className="space-y-1.5 text-xs text-slate-600 list-disc pl-4">
                        {result.thingsToAvoid.map((item, idx) => (
                          <li key={idx} className="leading-relaxed">{item}</li>
                        ))}
                      </ul>
                    </div>
                  )}

                  {result.beforeVisitTips?.length > 0 && (
                    <div className="bg-white rounded-2xl border border-blue-200/80 shadow-xs p-5 space-y-2.5">
                      <h3 className="text-sm font-bold text-blue-900 flex items-center gap-1.5">
                        <ClipboardCheck className="w-4 h-4 text-blue-600" />
                        Chuẩn bị trước khi đến khám
                      </h3>
                      <ul className="space-y-1.5 text-xs text-slate-600 list-disc pl-4">
                        {result.beforeVisitTips.map((item, idx) => (
                          <li key={idx} className="leading-relaxed">{item}</li>
                        ))}
                      </ul>
                    </div>
                  )}

                  <div className="bg-white rounded-2xl border border-rose-200 shadow-xs p-5 space-y-2.5">
                    <h3 className="text-sm font-bold text-rose-800 flex items-center gap-1.5">
                      <ShieldAlert className="w-4 h-4 text-rose-600" />
                      Dấu hiệu cần đi khám ngay
                    </h3>
                    <ul className="space-y-1.5 text-xs text-slate-600 list-disc pl-4">
                      {(result.redFlags || []).map((item, idx) => (
                        <li key={idx} className="leading-relaxed">{item}</li>
                      ))}
                    </ul>
                  </div>
                </div>
              </div>

              {/* Recommended Doctors */}
              <div className="bg-white rounded-2xl border border-slate-200 shadow-xs p-5 space-y-3">
                <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                  <Stethoscope className="w-4 h-4 text-blue-600" />
                  Bác Sĩ Chuyên Khoa Phù Hợp & Ca Trực Gần Nhất
                </h3>
                <div className="space-y-3">
                  {(result.recommendedDoctors || []).map((doc, idx) => (
                    <div
                      key={doc.doctorId}
                      className={`p-4 rounded-xl border flex flex-col sm:flex-row sm:items-center justify-between gap-3 ${
                        idx === 0 ? 'border-blue-300 bg-blue-50/40' : 'border-slate-200 bg-white'
                      }`}
                    >
                      <div className="space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-bold text-sm text-slate-900">{doc.fullName}</span>
                          {idx === 0 && (
                            <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-600 text-white">
                              Gợi ý hàng đầu
                            </span>
                          )}
                          {doc.onCallToday && (
                            <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-rose-100 text-rose-700 border border-rose-200">
                              Trực cấp cứu hôm nay
                            </span>
                          )}
                        </div>
                        <p className="text-xs text-blue-700 font-semibold">{doc.specialty}</p>
                        <p className="text-xs text-slate-500">{doc.matchReason}</p>
                        {doc.nextAvailableDate && (
                          <div className="inline-flex items-center gap-1.5 text-[11px] font-semibold text-emerald-700 bg-emerald-50 px-2.5 py-1 rounded-lg border border-emerald-200 mt-1">
                            <Clock className="w-3.5 h-3.5" />
                            <span>
                              Ca trống gần nhất: {doc.nextAvailableTime} ngày {doc.nextAvailableDate} ({doc.nextShiftLabel})
                            </span>
                          </div>
                        )}
                      </div>

                      <button
                        type="button"
                        onClick={() => handleBookDoctor(doc)}
                        className="inline-flex items-center justify-center gap-1.5 px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold shadow-xs transition shrink-0 cursor-pointer"
                      >
                        <span>Đặt lịch ngay</span>
                        <ArrowRight className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  ))}
                </div>
              </div>

              {/* Possible Conditions & Recommended Services */}
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="bg-white rounded-2xl border border-slate-200 shadow-xs p-5 space-y-3">
                  <h3 className="text-sm font-bold text-slate-900">Khả Năng Có Thể Gặp</h3>
                  <div className="space-y-2.5">
                    {(result.possibleConditions || []).map((cond, i) => (
                      <div key={i} className="p-3 rounded-xl bg-slate-50 border border-slate-100 text-xs space-y-1">
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-bold text-slate-800">{cond.name}</span>
                          <span className="px-2 py-0.5 rounded-md bg-blue-100 text-blue-700 text-[10px] font-bold">
                            {cond.probability}
                          </span>
                        </div>
                        <p className="text-slate-600 leading-relaxed">{cond.explanation}</p>
                      </div>
                    ))}
                  </div>
                </div>

                <div className="bg-white rounded-2xl border border-slate-200 shadow-xs p-5 space-y-3">
                  <h3 className="text-sm font-bold text-slate-900">Dịch Vụ Phòng Khám Gợi Ý</h3>
                  <div className="space-y-2.5">
                    {(result.recommendedServices || []).map((srv) => (
                      <div key={srv.serviceId} className="p-3 rounded-xl bg-slate-50 border border-slate-100 text-xs flex items-center justify-between gap-2">
                        <div>
                          <div className="font-bold text-slate-800">{srv.name}</div>
                          <div className="text-[11px] text-slate-500">
                            {srv.category} · ~{srv.estimatedDurationMinutes} phút
                          </div>
                        </div>
                        <span className="font-bold text-blue-700 shrink-0">{formatMoney(srv.price)}</span>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* Logged-in Patient History */}
          {isLoggedIn && (
            <div className="bg-white rounded-2xl border border-slate-200 shadow-xs p-5 space-y-3">
              <div className="flex items-center justify-between">
                <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                  <History className="w-4 h-4 text-blue-600" />
                  Lịch Sử Sàng Lọc AI Của Bạn ({history.length})
                </h3>
                {loadingHistory && <RefreshCw className="w-3.5 h-3.5 animate-spin text-slate-400" />}
              </div>

              {history.length === 0 ? (
                <p className="text-xs text-slate-400">Chưa có lịch sử sàng lọc nào được lưu.</p>
              ) : (
                <div className="space-y-2.5 max-h-[32rem] overflow-y-auto pr-1">
                  {history.map((item) => {
                    const isExpanded = expandedHistoryId === item.id;
                    const hasSavedDetails =
                      item.overallAdvice ||
                      item.possibleCauses?.length > 0 ||
                      item.painReliefTips?.length > 0 ||
                      item.homeCareAdvice?.length > 0 ||
                      item.thingsToAvoid?.length > 0 ||
                      item.beforeVisitTips?.length > 0;
                    return (
                      <div key={item.id} className="p-3.5 rounded-xl border border-slate-200 bg-slate-50/70 text-xs space-y-2">
                        <div className="flex items-start justify-between gap-3">
                          <div className="space-y-1">
                            <div className="flex flex-wrap items-center gap-2">
                              <span className="font-bold text-slate-800">{item.recommendedSpecialty}</span>
                              <span className="text-[10px] px-2 py-0.5 rounded-full bg-blue-100 text-blue-700 font-semibold">
                                {item.urgencyLabel || item.urgencyLevel}
                              </span>
                              <span className="text-[10px] text-slate-400 font-mono">
                                {item.createdAt ? String(item.createdAt).replace('T', ' ').slice(0, 16) : ''}
                              </span>
                            </div>
                            <p className="text-slate-600">{item.bookingSummaryNote || item.symptomsText}</p>
                            {item.recommendedDoctorName && (
                              <div className="text-[11px] text-slate-500">
                                Bác sĩ gợi ý: <strong className="text-slate-700">{item.recommendedDoctorName}</strong>
                              </div>
                            )}
                          </div>
                          <div className="flex items-center gap-1 shrink-0">
                            {hasSavedDetails && (
                              <button
                                type="button"
                                onClick={() => setExpandedHistoryId(isExpanded ? null : item.id)}
                                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-white border border-slate-200 text-[11px] font-semibold text-blue-700 hover:bg-blue-50 cursor-pointer"
                              >
                                <span>{isExpanded ? 'Thu gọn' : 'Xem lời khuyên & nguyên nhân'}</span>
                                {isExpanded ? <ChevronUp className="w-3.5 h-3.5" /> : <ChevronDown className="w-3.5 h-3.5" />}
                              </button>
                            )}
                            <button
                              type="button"
                              onClick={() => handleDeleteHistory(item.id)}
                              className="p-1.5 text-slate-400 hover:text-rose-600 rounded-lg hover:bg-rose-50 cursor-pointer"
                              title="Xóa bản ghi"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        </div>

                        {isExpanded && hasSavedDetails && (
                          <div className="pt-2.5 border-t border-slate-200/80 space-y-2.5 text-[11px] text-slate-600">
                            {item.overallAdvice && (
                              <div className="p-2.5 rounded-lg bg-indigo-50/70 border border-indigo-100 text-slate-700">
                                <strong className="text-indigo-900 block mb-0.5">Lời khuyên tổng quan:</strong>
                                {item.overallAdvice}
                              </div>
                            )}
                            {item.possibleCauses?.length > 0 && (
                              <div>
                                <strong className="text-amber-800 block mb-0.5">Nguyên nhân có thể gặp:</strong>
                                <ul className="list-disc pl-4 space-y-0.5">
                                  {item.possibleCauses.map((c, idx) => <li key={idx}>{c}</li>)}
                                </ul>
                              </div>
                            )}
                            {item.painReliefTips?.length > 0 && (
                              <div>
                                <strong className="text-teal-800 block mb-0.5">Cách giảm đau tạm thời:</strong>
                                <ul className="list-disc pl-4 space-y-0.5">
                                  {item.painReliefTips.map((p, idx) => <li key={idx}>{p}</li>)}
                                </ul>
                              </div>
                            )}
                            {item.homeCareAdvice?.length > 0 && (
                              <div>
                                <strong className="text-emerald-800 block mb-0.5">Nên làm tại nhà:</strong>
                                <ul className="list-disc pl-4 space-y-0.5">
                                  {item.homeCareAdvice.map((h, idx) => <li key={idx}>{h}</li>)}
                                </ul>
                              </div>
                            )}
                            {item.thingsToAvoid?.length > 0 && (
                              <div>
                                <strong className="text-orange-800 block mb-0.5">Điều cần tránh:</strong>
                                <ul className="list-disc pl-4 space-y-0.5">
                                  {item.thingsToAvoid.map((a, idx) => <li key={idx}>{a}</li>)}
                                </ul>
                              </div>
                            )}
                            {item.beforeVisitTips?.length > 0 && (
                              <div>
                                <strong className="text-blue-800 block mb-0.5">Chuẩn bị trước khi khám:</strong>
                                <ul className="list-disc pl-4 space-y-0.5">
                                  {item.beforeVisitTips.map((b, idx) => <li key={idx}>{b}</li>)}
                                </ul>
                              </div>
                            )}
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default AiDiagnosisPage;
