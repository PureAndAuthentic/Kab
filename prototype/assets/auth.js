/* ==========================================================================
   Kab 原型 · 认证工具模块
   统一处理：登录态检查、Token 管理、API 请求拦截、登出、Token 刷新
   ========================================================================== */

(function (global) {
  'use strict';

  const API_BASE = '/api/v1';
  const STORAGE_KEYS = {
    ACCESS_TOKEN: 'kab_access_token',
    TOKEN_TYPE: 'kab_token_type',
    EXPIRES_IN: 'kab_expires_in',
    USER: 'kab_user',
    REFRESH_AT: 'kab_refresh_at'
  };

  /* --------------------------------------------------------------- axios 实例 */
  const http = axios.create({
    baseURL: API_BASE,
    timeout: 15000,
    withCredentials: true, // 必须：携带 HttpOnly refresh_token cookie
    headers: { 'Content-Type': 'application/json' }
  });

  /* --------------------------------------------------------------- 请求拦截：注入 accessToken */
  http.interceptors.request.use(config => {
    const token = localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN);
    const tokenType = localStorage.getItem(STORAGE_KEYS.TOKEN_TYPE) || 'Bearer';
    if (token) {
      config.headers.Authorization = `${tokenType} ${token}`;
    }
    return config;
  }, err => Promise.reject(err));

  /* --------------------------------------------------------------- 响应拦截：401 自动刷新 */
  let isRefreshing = false;
  let pendingQueue = [];

  function flushQueue(error, token = null) {
    pendingQueue.forEach(cb => cb(error, token));
    pendingQueue = [];
  }

  http.interceptors.response.use(
    res => res,
    async err => {
      const originalRequest = err.config;
      if (!originalRequest) return Promise.reject(err);

      // 只有 401 且未重试过才尝试刷新
      if (err.response?.status === 401 && !originalRequest._retry) {
        // 登录、刷新、登出接口不触发刷新逻辑，避免循环
        const noRefreshUrls = ['/auth/login', '/auth/refresh', '/auth/logout', '/auth/switch-project'];
        if (noRefreshUrls.some(u => originalRequest.url.includes(u))) {
          return Promise.reject(err);
        }

        originalRequest._retry = true;

        if (isRefreshing) {
          // 排队等待刷新完成
          return new Promise((resolve, reject) => {
            pendingQueue.push((error, token) => {
              if (error) reject(error);
              else {
                originalRequest.headers.Authorization = `Bearer ${token}`;
                resolve(http(originalRequest));
              }
            });
          });
        }

        isRefreshing = true;
        try {
          const res = await axios.post(`${API_BASE}/auth/refresh`, {}, { withCredentials: true });
          const data = res.data;
          if (data.code === 0 && data.data) {
            localStorage.setItem(STORAGE_KEYS.ACCESS_TOKEN, data.data.accessToken);
            localStorage.setItem(STORAGE_KEYS.EXPIRES_IN, String(data.data.expiresIn || 7200));
            localStorage.setItem(STORAGE_KEYS.REFRESH_AT, String(Date.now() + (data.data.expiresIn || 7200) * 1000));
            flushQueue(null, data.data.accessToken);
            originalRequest.headers.Authorization = `Bearer ${data.data.accessToken}`;
            return http(originalRequest);
          }
          throw new Error('刷新失败');
        } catch (e) {
          flushQueue(e, null);
          // 刷新失败，清理本地状态并跳转登录页
          clearAuth();
          if (!window.location.pathname.endsWith('login.html')) {
            window.location.href = './login.html?expired=1';
          }
          return Promise.reject(e);
        } finally {
          isRefreshing = false;
        }
      }
      return Promise.reject(err);
    }
  );

  /* --------------------------------------------------------------- 认证工具函数 */

  /** 获取当前 accessToken */
  function getAccessToken() {
    return localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN);
  }

  /** 获取当前用户信息 */
  function getCurrentUser() {
    const s = localStorage.getItem(STORAGE_KEYS.USER);
    return s ? JSON.parse(s) : null;
  }

  /** 检查是否已登录（有 token） */
  function isLoggedIn() {
    return !!getAccessToken();
  }

  /** 登录成功后的存储 */
  function setAuth(data) {
    localStorage.setItem(STORAGE_KEYS.ACCESS_TOKEN, data.accessToken);
    localStorage.setItem(STORAGE_KEYS.TOKEN_TYPE, data.tokenType || 'Bearer');
    localStorage.setItem(STORAGE_KEYS.EXPIRES_IN, String(data.expiresIn || 7200));
    localStorage.setItem(STORAGE_KEYS.REFRESH_AT, String(Date.now() + (data.expiresIn || 7200) * 1000));
    if (data.user) {
      localStorage.setItem(STORAGE_KEYS.USER, JSON.stringify(data.user));
    }
  }

  /** 清理本地认证状态 */
  function clearAuth() {
    Object.values(STORAGE_KEYS).forEach(k => localStorage.removeItem(k));
  }

  /** 登出：调用后端吊销 accessToken jti + 删除 refreshToken cookie */
  async function logout() {
    try {
      await http.post('/auth/logout');
    } catch (e) {
      console.warn('登出接口调用失败，仍清理本地状态:', e);
    } finally {
      clearAuth();
      window.location.href = './login.html?logout=1';
    }
  }

  /** 切换项目：重新签发携带新 projectId 的 accessToken + refreshToken */
  async function switchProject(projectId) {
    const res = await http.post('/auth/switch-project', { projectId });
    const data = res.data;
    if (data.code === 0 && data.data) {
      localStorage.setItem(STORAGE_KEYS.ACCESS_TOKEN, data.data.accessToken);
      localStorage.setItem(STORAGE_KEYS.TOKEN_TYPE, data.data.tokenType || 'Bearer');
      localStorage.setItem(STORAGE_KEYS.EXPIRES_IN, String(data.data.expiresIn || 7200));
      localStorage.setItem(STORAGE_KEYS.REFRESH_AT, String(Date.now() + (data.data.expiresIn || 7200) * 1000));
      return data.data;
    }
    throw new Error(data.message || '切换项目失败');
  }

  /** 获取当前用户信息（/me） */
  async function fetchMe() {
    const res = await http.get('/auth/me');
    return res.data;
  }

  /** 启动前检查：若无 token 则重定向登录页（供主页 index.html 调用） */
  function guardOrRedirect(allowPaths = []) {
    const isLoginPage = window.location.pathname.endsWith('login.html');
    if (!isLoggedIn()) {
      if (!isLoginPage && !allowPaths.some(p => window.location.pathname.endsWith(p))) {
        window.location.href = './login.html?redirect=' + encodeURIComponent(window.location.pathname + window.location.search);
        return false;
      }
    } else if (isLoginPage) {
      // 已登录访问登录页，直接跳主页
      window.location.href = './index.html';
      return false;
    }
    return true;
  }

  /* --------------------------------------------------------------- 暴露全局 */
  global.KAB_AUTH = {
    http,
    getAccessToken,
    getCurrentUser,
    isLoggedIn,
    setAuth,
    clearAuth,
    logout,
    switchProject,
    fetchMe,
    guardOrRedirect,
    API_BASE,
    STORAGE_KEYS
  };
})(window);