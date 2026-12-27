import { PageTitle } from '../../components/UI';

export default function SlaEscalationsPage() {
  return (
    <>
      <PageTitle
        eyebrow="SLA MONITORING"
        title="SLA Escalations"
        description="Monitor unresolved SLA breaches and review tickets resolved after their deadlines."
      />
      <div className="panel" />
    </>
  );
}
