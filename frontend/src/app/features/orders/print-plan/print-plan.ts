import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { injectCurrentOrder } from '../orders';

@Component({
  imports: [RouterLink],
  selector: 'app-print-plan',
  styleUrl: './print-plan.scss',
  templateUrl: './print-plan.html',
})
export class PrintPlan {
  protected readonly order = injectCurrentOrder();
}
