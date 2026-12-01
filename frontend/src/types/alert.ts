export type AlertItem = {
  id: string;
  title: string;
  message?: string;
  category?: string;
  type?: 'critical' | 'warning' | 'info';
  createdAt?: string;
  read?: boolean;
};
