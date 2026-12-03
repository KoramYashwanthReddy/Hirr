export interface AdminProfileData {
  id: number | string;
  name: string;
  firstName?: string;
  lastName?: string;
  email: string;
  role: string;
  active: boolean;
  phone?: string;
  bio?: string;
  title?: string;
  department?: string;
  workLocation?: string;
  timezone?: string;
  employeeId?: string;
  twoFactorEnabled?: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface UpdateAdminProfilePayload {
  name: string;
  firstName?: string;
  lastName?: string;
  email?: string;
  phone?: string;
  bio?: string;
  title?: string;
  department?: string;
  workLocation?: string;
  timezone?: string;
  employeeId?: string;
}

export interface ChangePasswordPayload {
  currentPassword?: string;
  newPassword?: string;
  confirmPassword?: string;
}

export interface TwoFactorStatusData {
  enabled: boolean;
  type: string;
  email: string;
  confirmedAt?: string;
}

export interface DeviceTrustData {
  deviceId: string;
  deviceType: string;
  browser: string;
  operatingSystem: string;
  ipAddress: string;
  location: string;
  lastActive: string;
  isCurrentDevice: boolean;
  trustScore: number;
}

export interface AdminActivityLogItem {
  id: string;
  action: string;
  category: string;
  timestamp: string;
  ipAddress: string;
  status: 'SUCCESS' | 'WARNING' | 'FAILURE';
  correlationId: string;
  details: string;
}

export type ProfileTabId = 'overview' | 'security' | 'sessions' | 'audit';
