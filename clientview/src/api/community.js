import request from '../utils/request'

export const communityApi = {
  // 社区
  communityFeed: (params) => request.get('/community/posts', { params }),
  postDetail: (id) => request.get(`/community/posts/${id}`),
  createPost: (data) => request.post('/community/posts', data),
  deletePost: (id) => request.delete(`/community/posts/${id}`),
  addAnswer: (postId, data) => request.post(`/community/posts/${postId}/answers`, data),
  acceptAnswer: (answerId) => request.post(`/community/answers/${answerId}/accept`),
  deleteAnswer: (answerId) => request.delete(`/community/answers/${answerId}`),
  addComment: (postId, data) => request.post(`/community/posts/${postId}/comments`, data),
  toggleLike: (postId) => request.post(`/community/posts/${postId}/like`),
}
