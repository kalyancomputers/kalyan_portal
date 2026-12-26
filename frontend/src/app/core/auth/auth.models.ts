export type Role = 'ADMIN' | 'OFFICER' | 'ENGINEER';

export const ROLE_NAMES: Record<Role, string> = {
  ADMIN: 'Admin',
  OFFICER: 'Government Officer',
  ENGINEER: 'Engineer',
};

export interface User {
  id: number;
  username: string;
  fullName: string;
  role: Role;
  mustChangePassword: boolean;
}

export interface LoginResponse {
  accessToken: string;
  expiresInSeconds: number;
  user: User;
}
