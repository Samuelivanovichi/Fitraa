import { redirect } from "next/navigation";

export default function GeneratorRedirectPage() {
  redirect("/calendar?tab=ai");
}
