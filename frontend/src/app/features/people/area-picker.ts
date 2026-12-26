import { Component, computed, input, model } from '@angular/core';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { Division } from '../locations/location.models';
import { AreaLevel, AreaRef } from './people.models';

interface Row {
  ref: AreaRef;
  name: string;
  depth: number;
  /** A place above this one is ticked, so this one is included already. */
  covered: boolean;
  checked: boolean;
}

/** All places as a list with tick boxes. A ticked place includes everything under it. */
@Component({
  selector: 'app-area-picker',
  imports: [MatCheckboxModule],
  template: `
    @for (row of rows(); track row.ref.level + row.ref.id) {
      <div [style.padding-left.rem]="row.depth * 1.5">
        <mat-checkbox
          [checked]="row.checked || row.covered"
          [disabled]="row.covered"
          (change)="toggle(row, $event.checked)"
          >{{ row.name }}</mat-checkbox
        >
      </div>
    } @empty {
      <p>No areas yet. Add them under Divisions &amp; Talukas first.</p>
    }
  `,
  styles: `
    :host {
      display: block;
      max-height: 14rem;
      overflow-y: auto;
      border: 1px solid var(--portal-field-line);
      border-radius: 6px;
    }
    p {
      padding: 0.75rem;
    }
  `,
})
export class AreaPicker {
  readonly divisions = input.required<Division[]>();
  readonly selected = model.required<AreaRef[]>();

  protected readonly rows = computed(() => {
    const rows: Row[] = [];
    const add = (level: AreaLevel, id: number, name: string, depth: number, covered: boolean) => {
      const checked = this.selected().some((area) => area.level === level && area.id === id);
      rows.push({ ref: { level, id }, name, depth, covered, checked });
      return covered || checked;
    };
    for (const division of this.divisions()) {
      const inDivision = add('DIVISION', division.id, division.name, 0, false);
      for (const sub of division.subDivisions) {
        const inSub = add('SUB_DIVISION', sub.id, sub.name, 1, inDivision);
        for (const taluka of sub.talukas) {
          add('TALUKA', taluka.id, taluka.name, 2, inSub);
        }
      }
    }
    return rows;
  });

  protected toggle(row: Row, checked: boolean): void {
    const others = this.selected().filter(
      (area) => area.level !== row.ref.level || area.id !== row.ref.id,
    );
    this.selected.set(checked ? [...others, row.ref] : others);
    // Places that are now covered by a wider one are no longer chosen by themselves
    const covered = this.rows().filter((other) => other.covered);
    this.selected.update((areas) =>
      areas.filter((a) => !covered.some((c) => c.ref.level === a.level && c.ref.id === a.id)),
    );
  }
}
