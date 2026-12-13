import { Link } from 'react-router-dom';
import { Empty } from '../components/UI';
export default function NotFound({
  denied = false
}) {
  return <main className="standalone-message">
    <Empty title={denied ? 'This space needs different access.' : 'Looks like a wrong turn.'} text={denied ? 'Your account does not have access to this page.' : 'We couldn’t find that page. Let’s get you back on track.'} action={<Link className="button button-primary mt-5" to="/dashboard">Back to workspace</Link>} />
  </main>;
}
