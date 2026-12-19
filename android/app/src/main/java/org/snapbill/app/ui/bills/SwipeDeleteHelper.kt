package org.snapbill.app.ui.bills

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService

/** Attaches left-swipe-to-delete with a confirmation dialog to a BillAdapter RecyclerView. */
fun attachBillSwipeDelete(
    recyclerView: RecyclerView,
    adapter: BillAdapter,
    onChanged: () -> Unit
) {
    val context = recyclerView.context
    val density = context.resources.displayMetrics.density
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF3B30") }
    val trash: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_trash)?.mutate()
    trash?.setTint(Color.WHITE)

    val callback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
        override fun getMovementFlags(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder
        ): Int {
            val item = adapter.itemAt(viewHolder.bindingAdapterPosition)
            return if (item is BillListItem.Row) {
                makeMovementFlags(0, ItemTouchHelper.LEFT)
            } else {
                makeMovementFlags(0, 0)
            }
        }

        override fun onMove(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder
        ): Boolean = false

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
            val position = viewHolder.bindingAdapterPosition
            val item = adapter.itemAt(position) as? BillListItem.Row
            if (item == null) {
                onChanged()
                return
            }
            confirmDelete(context, item.bill) { confirmed ->
                if (confirmed) {
                    try {
                        BillService.deleteBill(item.bill.id)
                    } catch (_: Exception) {
                    }
                }
                onChanged()
            }
        }

        override fun onChildDraw(
            c: Canvas,
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            dX: Float,
            dY: Float,
            actionState: Int,
            isCurrentlyActive: Boolean
        ) {
            val itemView = viewHolder.itemView
            if (dX < 0f) {
                val fraction = (-dX / (itemView.width.coerceAtLeast(1))).coerceIn(0f, 1f)
                bgPaint.alpha = (255 * fraction).toInt()
                c.drawRect(
                    itemView.left.toFloat(),
                    itemView.top.toFloat(),
                    itemView.right.toFloat(),
                    itemView.bottom.toFloat(),
                    bgPaint
                )
                val iconSize = (20 * density).toInt()
                val margin = (18 * density).toInt()
                val left = itemView.right - margin - iconSize
                val top = itemView.top + (itemView.height - iconSize) / 2
                trash?.setBounds(left, top, left + iconSize, top + iconSize)
                trash?.alpha = (255 * fraction).toInt()
                trash?.draw(c)
            }
            super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
        }
    }
    ItemTouchHelper(callback).attachToRecyclerView(recyclerView)
}

fun confirmDelete(context: android.content.Context, bill: Bill, onResult: (Boolean) -> Unit) {
    var handled = false
    MaterialAlertDialogBuilder(context)
        .setTitle("删除这条账单？")
        .setMessage("删除后无法恢复，这条账单将从列表和分类中移除。")
        .setNegativeButton("取消") { _, _ ->
            handled = true
            onResult(false)
        }
        .setPositiveButton("删除") { _, _ ->
            handled = true
            onResult(true)
        }
        .setOnCancelListener {
            if (!handled) onResult(false)
        }
        .show()
}
