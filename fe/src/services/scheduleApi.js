import axiosClient from './axiosClient';

export const scheduleApi = {
  getBookingAvailability: (doctorId, date) => {
    return axiosClient.get('/schedules/availability', {
      params: { doctorId: doctorId || undefined, date },
    });
  },

  getDoctorsOnDate: (date) => {
    return axiosClient.get('/schedules/doctors-on-date', {
      params: { date: date || undefined },
    });
  },

  getRoster: (startDate, endDate, doctorId) => {
    return axiosClient.get('/schedules/roster', {
      params: {
        startDate,
        endDate,
        doctorId: doctorId || undefined,
      },
    });
  },

  getWeeklySchedules: (doctorId) => {
    return axiosClient.get('/schedules/weekly', {
      params: { doctorId: doctorId || undefined },
    });
  },

  saveWeeklySchedule: (doctorId, shifts) => {
    return axiosClient.put(`/schedules/weekly/${doctorId}`, { shifts });
  },

  getOverrides: (params = {}) => {
    return axiosClient.get('/schedules/overrides', { params });
  },

  createOverride: (data) => {
    return axiosClient.post('/schedules/overrides', data);
  },

  reviewOverride: (id, status, adminNote = '') => {
    return axiosClient.patch(`/schedules/overrides/${id}/review`, { status, adminNote });
  },

  deleteOverride: (id) => {
    return axiosClient.delete(`/schedules/overrides/${id}`);
  },
};

export default scheduleApi;
