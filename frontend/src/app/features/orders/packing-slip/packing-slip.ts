import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { injectCurrentOrder } from '../orders';

@Component({
  imports: [RouterLink],
  selector: 'app-packing-slip',
  styleUrl: './packing-slip.scss',
  templateUrl: './packing-slip.html',
})
export class PackingSlip {
  protected readonly order = injectCurrentOrder();
}
