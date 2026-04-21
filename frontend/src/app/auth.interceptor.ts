import { HttpInterceptorFn } from '@angular/common/http';

/**
 * Same JWT as SSE (`sessionStorage.access_token`). REST calls need this header; EventSource cannot
 * send it, so the stream uses `?access_token=` on the backend instead.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = sessionStorage.getItem('access_token');
  if (token && req.url.includes('/api/')) {
    req = req.clone({
      setHeaders: { Authorization: `Bearer ${token}` },
    });
  }
  return next(req);
};
