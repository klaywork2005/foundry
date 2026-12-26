import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CreateProductDesignRequest,
  DesignVariant,
  ProductDesign,
} from '../models/foundry-api';

@Injectable({ providedIn: 'root' })
export class CatalogApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/designs';

  listDesigns(): Observable<ProductDesign[]> {
    return this.http.get<ProductDesign[]>(this.baseUrl);
  }

  createDesign(request: CreateProductDesignRequest): Observable<ProductDesign> {
    return this.http.post<ProductDesign>(this.baseUrl, request);
  }

  getVariants(designId: number): Observable<DesignVariant[]> {
    return this.http.get<DesignVariant[]>(`${this.baseUrl}/${designId}/variants`);
  }
}
