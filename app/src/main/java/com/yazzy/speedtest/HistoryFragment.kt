package com.yazzy.speedtest

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.yazzy.speedtest.databinding.FragmentSecondBinding

class HistoryFragment : Fragment() {

    private var _binding: FragmentSecondBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SpeedTestViewModel by activityViewModels()
    private lateinit var adapter: HistoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSecondBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = HistoryAdapter { result ->
            showDeleteConfirmationDialog(result)
        }
        binding.rvHistory.adapter = adapter

        viewModel.historyResults.observe(viewLifecycleOwner) { results ->
            adapter.submitList(results)
        }

        binding.backArrow.setOnClickListener {
            findNavController().navigateUp()
        }

        binding.ivDeleteAll.setOnClickListener {
            showClearHistoryDialog()
        }
    }

    private fun showDeleteConfirmationDialog(result: SpeedTestResult) {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_clear_history)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val title = dialog.findViewById<TextView>(R.id.title)
        val message = dialog.findViewById<TextView>(R.id.message)
        val btnYes = dialog.findViewById<Button>(R.id.btnYes)
        val btnNo = dialog.findViewById<Button>(R.id.btnNo)

        title.text = "Delete Item"
        message.text = "Are you sure you want to delete this item?"

        btnYes.setOnClickListener {
            viewModel.deleteResult(result)
            dialog.dismiss()
        }

        btnNo.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun showClearHistoryDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_clear_history)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val btnYes = dialog.findViewById<Button>(R.id.btnYes)
        val btnNo = dialog.findViewById<Button>(R.id.btnNo)

        btnYes.setOnClickListener {
            viewModel.deleteAllResults()
            dialog.dismiss()
        }

        btnNo.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
