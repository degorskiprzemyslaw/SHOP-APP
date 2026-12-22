import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { ToastService } from './toast-service';

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const toast = inject(ToastService);

  return next(req).pipe(
    catchError((err: HttpErrorResponse) => {
      console.error(`HTTP ${err.status} ${req.method} ${req.url}`, err);

      if (err.status === 0) {
        toast.show('Cannot reach the server. Check that the services are running.');
      } else if (err.status >= 500) {
        toast.show('Something went wrong on the server. Please try again.');
      }

      return throwError(() => err);
    }),
  );
};
