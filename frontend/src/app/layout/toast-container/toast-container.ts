import { Component, inject } from '@angular/core';
import { ToastService } from '../../core/toast-service';

@Component({
  imports: [],
  selector: 'app-toast-container',
  styleUrl: './toast-container.scss',
  templateUrl: './toast-container.html',
})
export class ToastContainer {
  protected readonly toastService = inject(ToastService);
}
