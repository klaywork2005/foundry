import { Component, signal } from '@angular/core';
import {RouterOutlet, Routes} from '@angular/router';

@Component({
  imports: [RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App {
  protected readonly title = signal('frontend');
  protected readonly description = signal('Inventory, production and sales management system.');
  protected readonly environment = signal('Development environment');
}
