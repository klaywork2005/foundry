import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { injectCurrentOrder } from '../orders';

@Component({
  imports: [RouterLink],
  selector: 'app-order-detail',
  styleUrl: './order-detail.scss',
  templateUrl: './order-detail.html',
})
export class OrderDetail {
  protected readonly order = injectCurrentOrder();
}
