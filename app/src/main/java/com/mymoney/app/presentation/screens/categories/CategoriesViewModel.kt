package com.mymoney.app.presentation.screens.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.domain.model.Category
import com.mymoney.app.domain.model.CategoryGroup
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class CategoriesUiState(
    val categories: List<Category> = emptyList(),
    val pendingDeleteCategory: Category? = null,
    val pendingDeleteUsageCount: Int = 0,
    val message: String? = null
)

class CategoriesViewModel(
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    private val pendingDeleteCatFlow = MutableStateFlow<Category?>(null)
    private val pendingDeleteCountFlow = MutableStateFlow(0)
    private val messageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CategoriesUiState> = combine(
        categoryRepository.observeCategories(),
        pendingDeleteCatFlow,
        pendingDeleteCountFlow,
        messageFlow
    ) { cats, delCat, delCount, msg ->
        CategoriesUiState(cats, delCat, delCount, msg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    fun saveCategory(
        id: Long?,
        name: String,
        type: TransactionType,
        group: CategoryGroup,
        iconName: String,
        colorHex: Long
    ) {
        if (name.isBlank()) {
            messageFlow.value = "Tên danh mục không được để trống"
            return
        }
        viewModelScope.launch {
            runCatching {
                if (id == null) {
                    categoryRepository.addCategory(name, type, group, iconName, colorHex)
                } else {
                    categoryRepository.updateCategory(id, name, group, iconName, colorHex)
                }
            }.onSuccess {
                messageFlow.value = if (id == null) "Đã thêm danh mục" else "Đã cập nhật danh mục"
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi lưu danh mục"
            }
        }
    }

    fun requestDeleteCategory(category: Category) {
        viewModelScope.launch {
            val count = categoryRepository.countTransactionsUsingCategory(category.id)
            if (count == 0) {
                runCatching { categoryRepository.deleteCategory(category.id, null) }
                    .onSuccess { messageFlow.value = "Đã xóa danh mục ${category.name}" }
                    .onFailure { e -> messageFlow.value = e.message }
            } else {
                pendingDeleteCountFlow.value = count
                pendingDeleteCatFlow.value = category
            }
        }
    }

    fun confirmDeleteWithReassign(reassignToId: Long) {
        val cat = pendingDeleteCatFlow.value ?: return
        viewModelScope.launch {
            runCatching { categoryRepository.deleteCategory(cat.id, reassignToId) }
                .onSuccess {
                    pendingDeleteCatFlow.value = null
                    messageFlow.value = "Đã chuyển giao dịch và xóa danh mục ${cat.name}"
                }
                .onFailure { e ->
                    messageFlow.value = e.message ?: "Không thể xóa danh mục"
                }
        }
    }

    fun cancelDeleteDialog() {
        pendingDeleteCatFlow.value = null
    }

    fun clearMessage() {
        messageFlow.value = null
    }

    class Factory(private val categoryRepository: CategoryRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = CategoriesViewModel(categoryRepository) as T
    }
}
