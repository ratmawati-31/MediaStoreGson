package id.ac.polbeng.ratmawati.mediastoregson.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.github.f4b6a3.uuid.UuidCreator
import com.google.android.material.snackbar.Snackbar
import id.ac.polbeng.ratmawati.mediastoregson.R
import id.ac.polbeng.ratmawati.mediastoregson.data.User
import id.ac.polbeng.ratmawati.mediastoregson.data.UserRepository
import id.ac.polbeng.ratmawati.mediastoregson.databinding.ActivityMainBinding
import id.ac.polbeng.ratmawati.mediastoregson.viewmodel.UserViewModel
import id.ac.polbeng.ratmawati.mediastoregson.viewmodel.UserViewModelFactory

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: UserViewModel by viewModels {
        UserViewModelFactory(UserRepository(applicationContext))
    }
    private lateinit var userAdapter: UserAdapter
    private var selectedUserId: String? = null

    // Launcher untuk Export File JSON
    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            viewModel.exportToUri(it)
            Toast.makeText(this, "Berhasil export data", Toast.LENGTH_SHORT).show()
        }
    }

    // Launcher untuk Import File JSON (Menggunakan OpenDocument agar dialog Replace/Merge muncul)
    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                showImportMethodDialog(uri)
            } catch (e: Exception) {
                Toast.makeText(this, "Gagal membaca file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Tidak ada file yang dipilih", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupListeners()
        observeData()

        viewModel.loadUsers()
    }

    private fun setupRecyclerView() {
        userAdapter = UserAdapter(
            onEdit = { user ->
                selectedUserId = user.id
                binding.etId.setText(user.id)
                binding.etName.setText(user.name)
                binding.etEmail.setText(user.email)
                binding.btnAdd.text = getString(R.string.update)
            },
            onDelete = { user ->
                showDeleteConfirmationDialog(user)
            }
        )
        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = userAdapter
        }
    }

    private fun setupListeners() {
        binding.btnAdd.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val email = binding.etEmail.text.toString().trim()

            if (name.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "Nama dan Email tidak boleh kosong", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val id = selectedUserId ?: UuidCreator.getTimeOrderedEpoch().toString()
            val user = User(id = id, name = name, email = email)
            viewModel.addOrUpdate(user)

            clearForm()
        }

        binding.btnExport.setOnClickListener {
            exportLauncher.launch("user.json")
        }

        binding.btnImport.setOnClickListener {
            importLauncher.launch(arrayOf("application/json", "*/*"))
        }
    }

    private fun observeData() {
        viewModel.users.observe(this) { users ->
            userAdapter.submitList(users)
        }
    }

    private fun showDeleteConfirmationDialog(user: User) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Data")
            .setMessage("Yakin ingin menghapus user dengan id: ${user.id}?")
            .setPositiveButton("Ya") { _, _ ->
                viewModel.deleteUser(user)
                showUndoSnackbar()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showUndoSnackbar() {
        Snackbar.make(binding.main, "Data berhasil dihapus", Snackbar.LENGTH_LONG)
            .setAction("UNDO") {
                viewModel.undoDelete()
            }.show()
    }

    private fun showImportMethodDialog(uri: android.net.Uri) {
        AlertDialog.Builder(this)
            .setTitle("Import Data")
            .setMessage("Pilih metode import:")
            .setNeutralButton("Batal") { dialog, _ ->
                dialog.dismiss()
            }
            .setNegativeButton("Replace") { _, _ ->
                viewModel.importFromUri(uri)
                Toast.makeText(this, "Replace berhasil", Toast.LENGTH_SHORT).show()
            }
            .setPositiveButton("Merge") { _, _ ->
                viewModel.mergeImport(uri)
                Toast.makeText(this, "Merge berhasil", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun clearForm() {
        selectedUserId = null
        binding.etId.setText("")
        binding.etName.setText("")
        binding.etEmail.setText("")
        binding.btnAdd.text = getString(R.string.add)
    }
}