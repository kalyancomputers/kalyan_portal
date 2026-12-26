export type AreaLevel = 'DIVISION' | 'SUB_DIVISION' | 'TALUKA';

export interface AreaRef {
  level: AreaLevel;
  id: number;
}

export interface NamedArea extends AreaRef {
  label: string;
}

export interface Person {
  id: number;
  username: string;
  fullName: string;
  designation: string | null;
  email: string | null;
  phone: string | null;
  active: boolean;
  mustChangePassword: boolean;
  areas: NamedArea[];
}

export interface TemporaryPassword {
  username: string;
  temporaryPassword: string;
}

/** The two screens differ only in their texts and in the areas. */
export interface PeopleKind {
  url: string;
  title: string;
  subtitle: string;
  addLabel: string;
  nameLabel: string;
  withAreas: boolean;
}

export const ENGINEERS: PeopleKind = {
  url: '/api/engineers',
  title: 'Engineers & Staff',
  subtitle: 'People who can be assigned to projects',
  addLabel: 'Add engineer / staff',
  nameLabel: 'Name',
  withAreas: false,
};

export const OFFICERS: PeopleKind = {
  url: '/api/officers',
  title: 'Government Officers',
  subtitle: 'Add officers and choose which areas they can view',
  addLabel: 'Add officer',
  nameLabel: 'Officer',
  withAreas: true,
};
