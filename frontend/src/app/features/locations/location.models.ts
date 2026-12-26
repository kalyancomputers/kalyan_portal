export interface Area {
  id: number;
  name: string;
}

export interface SubDivision extends Area {
  talukas: Area[];
}

export interface Division extends Area {
  subDivisions: SubDivision[];
}
