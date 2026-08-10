package com.tallykhata.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.srconfectionery.app.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainViewModel(private val db: AppDatabase): ViewModel() {
    val customers = db.customerDao().all()
    fun addCustomer(name:String, phone:String) = viewModelScope.launch {
        if(name.isNotBlank()) db.customerDao().insert(Customer(name=name.trim(), phone=phone.trim()))
    }
    fun addTransaction(customerId:Long, type:String, amount:Double, note:String) = viewModelScope.launch {
        if(amount>0) db.transactionDao().insert(KhataTransaction(customerId=customerId,type=type,amount=amount,note=note))
    }
    fun transactions(id:Long) = db.transactionDao().forCustomer(id)
}

class VMFactory(private val db:AppDatabase): ViewModelProvider.Factory {
    override fun <T: ViewModel> create(modelClass:Class<T>):T = MainViewModel(db) as T
}

class MainActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
        val db=AppDatabase.get(this)
        setContent { MaterialTheme { val vm:MainViewModel=androidx.lifecycle.viewmodel.compose.viewModel(factory=VMFactory(db)); TallyApp(vm) } }
    }
}

@Composable fun TallyApp(vm:MainViewModel) {
    var selected by remember { mutableStateOf<Customer?>(null) }
    if(selected==null) Home(vm){selected=it} else KhataScreen(vm,selected!!){selected=null}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Home(vm:MainViewModel,onOpen:(Customer)->Unit) {
    val customers by vm.customers.collectAsState(emptyList())
    var show by remember{mutableStateOf(false)}
    Scaffold(topBar={TopAppBar(title={Text("আমার খাতা")})},
        floatingActionButton={FloatingActionButton(onClick={show=true}){Text("+")}}) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item { Text("কাস্টমার", style=MaterialTheme.typography.titleLarge, modifier=Modifier.padding(16.dp)) }
            items(customers){ c -> Card(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=5.dp), onClick={onOpen(c)}) {
                Column(Modifier.padding(16.dp)){ Text(c.name,style=MaterialTheme.typography.titleMedium); if(c.phone.isNotBlank()) Text(c.phone) }
            }}
        }
    }
    if(show) AddCustomerDialog({show=false}){n,p->vm.addCustomer(n,p);show=false}
}

@Composable fun AddCustomerDialog(onDismiss:()->Unit,onSave:(String,String)->Unit) {
    var name by remember{mutableStateOf("")}; var phone by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=onDismiss,title={Text("নতুন কাস্টমার")},text={
        Column{OutlinedTextField(name,{name=it},label={Text("নাম")},singleLine=true)
        Spacer(Modifier.height(8.dp)); OutlinedTextField(phone,{phone=it},label={Text("মোবাইল")},singleLine=true)}
    },confirmButton={Button(onClick={ {onSave(name,phone)} },enabled=name.isNotBlank()){Text("যোগ করুন")}},dismissButton={TextButton(onClick=onDismiss){Text("বাতিল")}})
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun KhataScreen(vm:MainViewModel,c:Customer,onBack:()->Unit) {
    val tx by vm.transactions(c.id).collectAsState(emptyList())
    var show by remember{mutableStateOf(false)}
    val balance=tx.fold(0.0){s,t->s + if(t.type=="DUE") t.amount else -t.amount}
    Scaffold(topBar={TopAppBar(title={Text(c.name)},navigationIcon={TextButton(onClick=onBack){Text("‹")}})},
        floatingActionButton={FloatingActionButton(onClick={show=true}){Text("+")}}) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Card(Modifier.fillMaxWidth().padding(12.dp)){Column(Modifier.padding(18.dp)){
                Text(if(balance>=0)"পাওনা" else "অগ্রিম",style=MaterialTheme.typography.labelLarge)
                Text("৳ ${"%.2f".format(kotlin.math.abs(balance))}",style=MaterialTheme.typography.headlineMedium)
            }}
            LazyColumn(Modifier.fillMaxSize()){items(tx){t->
                ListItem(headlineContent={Text(if(t.type=="DUE")"বাকি: ৳ ${"%.2f".format(t.amount)}" else "জমা: ৳ ${"%.2f".format(t.amount)}")},
                    supportingContent={Text("${SimpleDateFormat("dd MMM yyyy, hh:mm a",Locale("bn")).format(Date(t.createdAt))}${if(t.note.isNotBlank())" • ${t.note}" else ""}")})
                HorizontalDivider()
            }}
        }
    }
    if(show) AddTransactionDialog({show=false}){type,amount,note->vm.addTransaction(c.id,type,amount,note);show=false}
}

@Composable fun AddTransactionDialog(onDismiss:()->Unit,onSave:(String,Double,String)->Unit) {
    var type by remember{mutableStateOf("DUE")}; var amount by remember{mutableStateOf("")}; var note by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=onDismiss,title={Text("লেনদেন যোগ করুন")},text={
        Column{
            Row{FilterChip(type=="DUE",{type="DUE"},{label={Text("বাকি")}});Spacer(Modifier.width(8.dp));FilterChip(type=="PAY",{type="PAY"},{label={Text("জমা")}})}
            Spacer(Modifier.height(8.dp));OutlinedTextField(amount,{amount=it},label={Text("টাকার পরিমাণ")},singleLine=true)
            Spacer(Modifier.height(8.dp));OutlinedTextField(note,{note=it},label={Text("নোট (ঐচ্ছিক)")},singleLine=true)
        }
    },confirmButton={Button(onClick={amount.toDoubleOrNull()?.let{onSave(type,it,note)}} ,enabled=(amount.toDoubleOrNull()?:0.0)>0){Text("সেভ")}},dismissButton={TextButton(onClick=onDismiss){Text("বাতিল")}})
}
