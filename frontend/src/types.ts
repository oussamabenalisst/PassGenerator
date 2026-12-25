export type Role = number;

export type User = {
  id_user: number;
  email: string;
  username: string;
  phone: string;
  date_created?: string | null;
  id_role: Role;
};

export type Account = {
  id_account: number;
  account_type: string;
  account_username: string;
  account_pass?: string;
  date_created?: string | null;
  date_updated?: string | null;
};

export type MessageType = "success" | "error" | "";

export type ConfirmDelete =
  | { kind: "user" | "account"; id: number }
  | null;
