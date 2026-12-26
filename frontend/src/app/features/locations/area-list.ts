import { Component, inject, input, output, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Confirm } from '../../shared/confirm-dialog';
import { Toast } from '../../shared/toast';
import { Area } from './location.models';

/** One column: a list of areas with add, rename and delete. */
@Component({
  selector: 'app-area-list',
  imports: [ReactiveFormsModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  templateUrl: './area-list.html',
  styleUrl: './area-list.scss',
})
export class AreaList {
  readonly #confirm = inject(Confirm);
  readonly #toast = inject(Toast);

  readonly title = input.required<string>();
  readonly subtitle = input.required<string>();
  readonly areas = input.required<Area[]>();
  readonly selectable = input(false);
  readonly selectedId = input<number | null>(null);
  /** Off while there is nothing selected in the column before this one. */
  readonly enabled = input(true);
  readonly add = input.required<(name: string) => Promise<void>>();
  readonly rename = input.required<(id: number, name: string) => Promise<void>>();
  readonly remove = input.required<(id: number) => Promise<void>>();
  readonly picked = output<number>();

  protected readonly newName = new FormControl('', { nonNullable: true });
  protected readonly changedName = new FormControl('', { nonNullable: true });
  protected readonly editingId = signal<number | null>(null);
  protected readonly busy = signal(false);

  protected async addArea(): Promise<void> {
    const name = this.newName.value.trim();
    if (name && (await this.#run(() => this.add()(name), `${name} added.`))) {
      this.newName.reset();
    }
  }

  protected startRename(area: Area): void {
    this.changedName.setValue(area.name);
    this.editingId.set(area.id);
  }

  protected async saveRename(area: Area): Promise<void> {
    const name = this.changedName.value.trim();
    if (
      name &&
      (name === area.name ||
        (await this.#run(() => this.rename()(area.id, name), `${area.name} renamed to ${name}.`)))
    ) {
      this.editingId.set(null);
    }
  }

  protected async removeArea(area: Area): Promise<void> {
    const sure = await this.#confirm.ask({
      title: `Delete ${area.name}?`,
      text: 'This cannot be undone.',
      action: 'Delete',
    });
    if (sure) {
      await this.#run(() => this.remove()(area.id), `${area.name} deleted.`);
    }
  }

  async #run(change: () => Promise<void>, success: string): Promise<boolean> {
    if (this.busy()) {
      return false;
    }
    this.busy.set(true);
    this.#toast.clear();
    try {
      await change();
      this.#toast.success(success);
      return true;
    } catch (error) {
      this.#toast.error(error);
      return false;
    } finally {
      this.busy.set(false);
    }
  }
}
