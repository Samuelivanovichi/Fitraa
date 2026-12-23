import { redirect } from "next/navigation";

export default function RoutinesRedirectPage() {
  redirect("/calendar?tab=routines");
}
