import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { injectCurrentOrder } from '../orders';

@Component({
  imports: [RouterLink],
  selector: 'app-shipment',
  styleUrl: './shipment.scss',
  templateUrl: './shipment.html',
})
export class Shipment {
  protected readonly order = injectCurrentOrder();
}
