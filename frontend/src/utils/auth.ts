import { ROUTES } from '../constants';
import type { UserRole } from '../types';

export function getDefaultRouteByRole(role?: UserRole | null): string {
  switch (role) {
    case 'ADMIN':
      return ROUTES.ADMIN;
    case 'EMPLOYEE':
      return ROUTES.EMPLOYEE;
    case 'CUSTOMER':
      return ROUTES.HOME;
    default:
      return ROUTES.LOGIN;
  }
}
