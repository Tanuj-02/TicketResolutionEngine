import { CommentItem } from './CommentItem';

export function CommentList({ comments, currentUser, onReply, onEdit, onDelete }) {
  if (!comments || comments.length === 0) {
    return (
      <div className="rounded-lg border border-dashed border-slate-200 bg-slate-50 px-4 py-8 text-center">
        <p className="text-sm font-medium text-slate-600">No comments yet</p>
        <p className="mt-1 text-xs text-slate-500">
          Start the discussion by posting a comment below.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-5">
      {comments.map((comment) => (
        <div key={comment.id} className="border-b border-slate-100 pb-5 last:border-b-0 last:pb-0">
          <CommentItem
            comment={comment}
            currentUser={currentUser}
            onReply={onReply}
            onEdit={onEdit}
            onDelete={onDelete}
          />
        </div>
      ))}
    </div>
  );
}
