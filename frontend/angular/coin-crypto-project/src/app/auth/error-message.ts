import { HttpErrorResponse } from '@angular/common/http';

/** The API explains errors in the "detail" field. */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'The server can\'t be reached. Please try again.';
    }
    if (typeof error.error?.detail === 'string') {
      return error.error.detail;
    }
  }
  return 'Something went wrong. Please try again.';
}
