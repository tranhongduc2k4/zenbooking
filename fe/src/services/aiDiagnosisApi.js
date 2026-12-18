import axiosClient from './axiosClient';

export const aiDiagnosisApi = {
  analyze: (payload) => {
    return axiosClient.post('/ai-diagnosis/analyze', payload);
  },

  getHistory: () => {
    return axiosClient.get('/ai-diagnosis/history');
  },

  deleteHistory: (id) => {
    return axiosClient.delete(`/ai-diagnosis/history/${id}`);
  },
};

export default aiDiagnosisApi;
