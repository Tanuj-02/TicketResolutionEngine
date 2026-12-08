export function formatRoleLabel(role) {
  switch (role) {
    case 'ADMIN':
      return 'Admin';
    case 'AGENT':
      return 'Support Agent';
    case 'USER':
      return 'Employee';
    default:
      return role || 'User';
  }
}
