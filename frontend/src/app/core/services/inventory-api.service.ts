import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CreatePhysicalItemRequest,
  PhysicalItem,
  PhysicalItemStatus,
} from '../models/foundry-api';

@Injectable({ providedIn: 'root' })
export class InventoryApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/items';

  listItems(status?: PhysicalItemStatus): Observable<PhysicalItem[]> {
    const params = status ? new HttpParams().set('status', status) : undefined;
    return this.http.get<PhysicalItem[]>(this.baseUrl, { params });
  }

  createItem(request: CreatePhysicalItemRequest): Observable<PhysicalItem> {
    return this.http.post<PhysicalItem>(this.baseUrl, request);
  }
}
