import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../../core/errors/api-error';
import { AreaList } from './area-list';
import { Division } from './location.models';

const URL = '/api/locations';

@Component({
  selector: 'app-locations-page',
  imports: [AreaList],
  templateUrl: './locations-page.html',
  styleUrl: './locations-page.scss',
})
export class LocationsPage {
  readonly #http = inject(HttpClient);
  readonly #divisionId = signal<number | null>(null);
  readonly #subDivisionId = signal<number | null>(null);

  protected readonly divisions = signal<Division[]>([]);
  protected readonly loaded = signal(false);
  protected readonly error = signal('');

  // The first entry counts as selected until the user picks one, or after the picked one is deleted
  protected readonly division = computed(
    () => this.divisions().find((d) => d.id === this.#divisionId()) ?? this.divisions().at(0),
  );
  protected readonly subDivision = computed(() => {
    const all = this.division()?.subDivisions ?? [];
    return all.find((s) => s.id === this.#subDivisionId()) ?? all.at(0);
  });

  protected readonly addDivision = (name: string) =>
    this.#change(this.#http.post(`${URL}/divisions`, { name }));
  protected readonly addSubDivision = (name: string) =>
    this.#change(
      this.#http.post(`${URL}/divisions/${this.division()?.id}/sub-divisions`, { name }),
    );
  protected readonly addTaluka = (name: string) =>
    this.#change(
      this.#http.post(`${URL}/sub-divisions/${this.subDivision()?.id}/talukas`, { name }),
    );

  protected readonly renameDivision = this.#renameIn('divisions');
  protected readonly renameSubDivision = this.#renameIn('sub-divisions');
  protected readonly renameTaluka = this.#renameIn('talukas');
  protected readonly removeDivision = this.#removeFrom('divisions');
  protected readonly removeSubDivision = this.#removeFrom('sub-divisions');
  protected readonly removeTaluka = this.#removeFrom('talukas');

  constructor() {
    void this.#load().catch((error) => this.error.set(errorMessage(error)));
  }

  protected pickDivision(id: number): void {
    this.#divisionId.set(id);
    this.#subDivisionId.set(null);
  }

  protected pickSubDivision(id: number): void {
    this.#subDivisionId.set(id);
  }

  #renameIn(list: string) {
    return (id: number, name: string) =>
      this.#change(this.#http.put(`${URL}/${list}/${id}`, { name }));
  }

  #removeFrom(list: string) {
    return (id: number) => this.#change(this.#http.delete(`${URL}/${list}/${id}`));
  }

  async #change(request: ReturnType<HttpClient['post']>): Promise<void> {
    await firstValueFrom(request);
    await this.#load();
  }

  async #load(): Promise<void> {
    this.divisions.set(await firstValueFrom(this.#http.get<Division[]>(URL)));
    this.loaded.set(true);
  }
}
