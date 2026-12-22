import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { orders } from '../orders';

@Component({
  imports: [RouterLink],
  selector: 'app-order-list',
  styleUrl: './order-list.scss',
  templateUrl: './order-list.html',
})
export class OrderList {
  protected readonly orders = orders;
}
