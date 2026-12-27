import { HttpErrorResponse } from '@angular/common/http';

export type PhysicalItemStatus =
  | 'PRINTING'
  | 'CLEANUP'
  | 'ASSEMBLY'
  | 'PRIMING'
  | 'PAINTING'
  | 'AVAILABLE'
  | 'RESERVED'
  | 'SOLD';

export interface ProductDesign {
  id: number;
  skuPrefix: string;
  name: string;
  description: string | null;
  active: boolean;
}

export interface CreateProductDesignRequest {
  skuPrefix: string;
  name: string;
  description?: string | null;
}

export interface DesignVariant {
  designId: number;
  designName: string;
  sizeInches: number;
  finishCode: string;
  finishName: string;
  handpainted: boolean;
  price: number;
}

export interface PhysicalItem {
  id: number;
  designId: number;
  designName: string;
  sizeInches: number;
  finishCode: string;
  finishName: string;
  handpainted: boolean;
  itemCode: string;
  status: PhysicalItemStatus;
  productionCost: number | null;
  listPrice: number;
}

export interface CreatePhysicalItemRequest {
  designId: number;
  sizeInches: number;
  finishCode: string;
  itemCode: string;
  productionCost?: number | null;
}

export interface ApiErrorResponse {
  status: number;
  error: string;
  message: string;
  fieldErrors: Record<string, string>;
  timestamp: string;
}

export interface AuthUser {
  username: string;
  roles: string[];
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface RecentOrderSummary {
  id: number;
  orderNumber: string;
  status: string;
  totalAmount: number;
}

export interface DashboardSummary {
  totalOrders: number;
  openOrders: number;
  totalItems: number;
  inProductionItems: number;
  availableItems: number;
  soldItems: number;
  totalRevenue: number;
  totalProductionCost: number;
  grossProfit: number;
  recentOrders: RecentOrderSummary[];
}

export function extractApiErrorMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as Partial<ApiErrorResponse> | null;
    if (body?.message) {
      return body.message;
    }
    if (err.status === 0) {
      return 'Could not reach the Foundry backend API. Make sure Spring Boot is running on port 8080.';
    }
    return `Request failed (${err.status}).`;
  }
  return 'An unexpected error occurred.';
}
